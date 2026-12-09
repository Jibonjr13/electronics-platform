package com.electronics.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.security.jwt")
public class JwtProperties {

    private String issuer;

    private String secret;

    // Access token: 15 minutes
    private long accessTokenExpiration = 900;

    // Refresh token idle expiration: 30 days
    private long refreshTokenExpiration = 2592000;

    // Session idle expiration: 30 days
    private long idleSessionExpiration = 2592000;

    // Absolute session expiration: 90 days
    private long absoluteSessionExpiration = 7776000;

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getAccessTokenExpiration() {
        return accessTokenExpiration;
    }

    public void setAccessTokenExpiration(long accessTokenExpiration) {
        this.accessTokenExpiration = accessTokenExpiration;
    }

    public long getRefreshTokenExpiration() {
        return refreshTokenExpiration;
    }

    public void setRefreshTokenExpiration(long refreshTokenExpiration) {
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    public long getIdleSessionExpiration() {
        return idleSessionExpiration;
    }

    public void setIdleSessionExpiration(long idleSessionExpiration) {
        this.idleSessionExpiration = idleSessionExpiration;
    }

    public long getAbsoluteSessionExpiration() {
        return absoluteSessionExpiration;
    }

    public void setAbsoluteSessionExpiration(long absoluteSessionExpiration) {
        this.absoluteSessionExpiration = absoluteSessionExpiration;
    }
}