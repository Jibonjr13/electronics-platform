package com.electronics.backend.config;

import com.electronics.backend.security.DatabaseJwtGrantedAuthoritiesConverter;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class NotificationWebSocketJwtInterceptor implements ChannelInterceptor {
    private final JwtDecoder decoder;
    private final DatabaseJwtGrantedAuthoritiesConverter authoritiesConverter;
    public NotificationWebSocketJwtInterceptor(JwtDecoder decoder, DatabaseJwtGrantedAuthoritiesConverter authoritiesConverter) {
        this.decoder = decoder; this.authoritiesConverter = authoritiesConverter;
    }
    @Override public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) return message;
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authorization = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
            if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length() <= 7)
                throw new AccessDeniedException("A valid bearer token is required for notification WebSocket access");
            try {
                Jwt jwt = decoder.decode(authorization.substring(7));
                if (accessor.getSessionAttributes() != null) accessor.getSessionAttributes().put("notificationJwt", jwt.getTokenValue());
                Collection<GrantedAuthority> authorities = authoritiesConverter.convert(jwt);
                if (authorities == null || authorities.isEmpty()) throw new AccessDeniedException("WebSocket session is expired or revoked");
                JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
                accessor.setUser(authentication);
            } catch (RuntimeException exception) {
                throw new AccessDeniedException("Notification WebSocket authentication failed", exception);
            }
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            if (accessor.getUser() == null) throw new AccessDeniedException("Authenticated WebSocket session required");
            String destination = accessor.getDestination();
            if (!"/user/queue/notifications".equals(destination) && !"/user/queue/marketplace".equals(destination)) throw new AccessDeniedException("Subscription destination is not allowed");
        } else if (StompCommand.SEND.equals(accessor.getCommand())) {
            throw new AccessDeniedException("Client messages are not accepted on the notification channel");
        } else if (StompCommand.MESSAGE.equals(accessor.getCommand())) {
            try {
                Jwt jwt;
                if (accessor.getUser() instanceof JwtAuthenticationToken authentication) {
                    jwt = authentication.getToken();
                } else {
                    Object tokenValue = accessor.getSessionAttributes() == null ? null : accessor.getSessionAttributes().get("notificationJwt");
                    if (!(tokenValue instanceof String token)) return message;
                    jwt = decoder.decode(token);
                }
                Collection<GrantedAuthority> currentAuthorities = authoritiesConverter.convert(jwt);
                if (currentAuthorities == null || currentAuthorities.isEmpty()) throw new AccessDeniedException("WebSocket authentication has expired or was revoked");
            } catch (RuntimeException exception) {
                if (exception instanceof AccessDeniedException denied) throw denied;
                throw new AccessDeniedException("WebSocket authentication has expired or was revoked", exception);
            }
        }
        return message;
    }
}
