package com.electronics.backend.service;

import com.electronics.backend.entity.UserSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class SessionMetadataService {
    public void capture(UserSession session) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) return;
        HttpServletRequest request = attributes.getRequest();
        String userAgent = request.getHeader("User-Agent");
        if (userAgent != null) {
            userAgent = userAgent.replaceAll("[\\r\\n\\t]", " ").trim();
            if (userAgent.length() > 500) userAgent = userAgent.substring(0, 500);
            session.setUserAgent(userAgent);
            session.setDeviceLabel(describe(userAgent));
        }
        String remoteAddress = request.getRemoteAddr();
        if (remoteAddress != null && remoteAddress.length() <= 45) session.setIpAddress(remoteAddress);
    }

    private String describe(String agent) {
        String os = agent.contains("Windows") ? "Windows" : agent.contains("Android") ? "Android"
                : agent.contains("iPhone") || agent.contains("iPad") ? "iOS" : agent.contains("Mac OS") ? "macOS"
                : agent.contains("Linux") ? "Linux" : "Unknown OS";
        String browser = agent.contains("Edg/") ? "Edge" : agent.contains("Chrome/") ? "Chrome"
                : agent.contains("Firefox/") ? "Firefox" : agent.contains("Safari/") ? "Safari" : "Browser";
        return browser + " on " + os;
    }
}
