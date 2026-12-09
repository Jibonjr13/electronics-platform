package com.electronics.backend.service;

import com.electronics.backend.config.JwtProperties;
import com.electronics.backend.dto.LoginResponse;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.JwtService;
import com.electronics.backend.security.TokenGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class WebAuthnLoginService {
    private final WebAuthnService webAuthn;
    private final UserSessionRepository sessions;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final TokenGenerator tokenGenerator;
    private final SessionMetadataService metadata;
    private final AppNotificationService notifications;
    private final AuthRateLimitService rateLimits;

    public WebAuthnLoginService(WebAuthnService webAuthn, UserSessionRepository sessions, JwtService jwtService,
            JwtProperties jwtProperties, TokenGenerator tokenGenerator, SessionMetadataService metadata,
            AppNotificationService notifications, AuthRateLimitService rateLimits) {
        this.webAuthn=webAuthn; this.sessions=sessions; this.jwtService=jwtService; this.jwtProperties=jwtProperties;
        this.tokenGenerator=tokenGenerator; this.metadata=metadata; this.notifications=notifications; this.rateLimits=rateLimits;
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public java.util.Map<String,Object> options(String email) {
        String normalized=email==null?"":email.trim().toLowerCase(java.util.Locale.ROOT);
        if (!rateLimits.allowRequest("PASSKEY_LOGIN:"+normalized,5,java.time.Duration.ofMinutes(15),java.time.Duration.ofMinutes(15)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many passkey sign-in attempts");
        return webAuthn.authenticationOptions(normalized);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public LoginResponse verify(String email,String credentialId,String clientData,String authenticatorData,String signature) {
        String normalized=email==null?"":email.trim().toLowerCase(java.util.Locale.ROOT);
        if (!rateLimits.allowRequest("PASSKEY_VERIFY:"+normalized,5,java.time.Duration.ofMinutes(15),java.time.Duration.ofMinutes(15)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many passkey verification attempts");
        User user=webAuthn.verifyAuthentication(normalized,credentialId,clientData,authenticatorData,signature);
        LocalDateTime now=LocalDateTime.now();
        long idle=jwtProperties.getIdleSessionExpiration(), absolute=jwtProperties.getAbsoluteSessionExpiration();
        if(idle<=0||absolute<=0||idle>absolute) throw new IllegalStateException("Invalid JWT session expiration configuration");
        String refresh=tokenGenerator.generateToken(); UserSession session=new UserSession(); session.setUser(user);
        session.setRefreshTokenHash(tokenGenerator.hashToken(refresh)); session.setFamilyId(UUID.randomUUID().toString());
        session.setExpiresAt(now.plusSeconds(idle)); session.setAbsoluteExpiresAt(now.plusSeconds(absolute)); session.setLastUsedAt(now); metadata.capture(session);
        UserSession saved=sessions.saveAndFlush(session);
        Set<String> roles=user.getRoles().stream().map(r->r.getName()).collect(Collectors.toSet());
        notifications.create(user.getId(),null,"LOGIN_SECURITY","Passkey sign-in to your account","A passkey was used to sign in to your account.","/account?section=devices","passkey-login:"+saved.getId());
        String access=jwtService.generateAccessToken(user.getEmail(),roles,saved.getId(),user.getTokenVersion());
        rateLimits.clearAttempts("PASSKEY_LOGIN:"+normalized);
        rateLimits.clearAttempts("PASSKEY_VERIFY:"+normalized);
        return new LoginResponse(access,refresh,"Bearer",jwtProperties.getAccessTokenExpiration());
    }
}
