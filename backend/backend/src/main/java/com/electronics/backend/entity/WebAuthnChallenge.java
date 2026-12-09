package com.electronics.backend.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Getter @Setter @Entity @Table(name="webauthn_challenges", indexes=@Index(name="idx_webauthn_challenge_user_purpose", columnList="user_id,purpose,created_at"))
public class WebAuthnChallenge {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id",nullable=false) private User user;
 @Column(nullable=false,length=20) private String purpose;
 @Column(nullable=false,length=128) private String challenge;
 @Column(name="expires_at",nullable=false) private LocalDateTime expiresAt;
 @Column(name="consumed_at") private LocalDateTime consumedAt;
 @Column(name="created_at",nullable=false) private LocalDateTime createdAt=LocalDateTime.now();
}
