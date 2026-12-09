package com.electronics.backend.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Getter @Setter @Entity @Table(name="webauthn_credentials", uniqueConstraints=@UniqueConstraint(name="uk_webauthn_credential_id",columnNames="credential_id"), indexes=@Index(name="idx_webauthn_credential_user",columnList="user_id"))
public class WebAuthnCredential {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="user_id",nullable=false) private User user;
 @Column(name="credential_id",nullable=false,length=1400) private String credentialId;
 @Column(name="public_key",nullable=false,length=2048) private String publicKey;
 @Column(nullable=false,length=10) private String algorithm;
 @Column(name="sign_count",nullable=false) private long signCount;
 @Column(length=80) private String label;
 @Column(name="created_at",nullable=false) private LocalDateTime createdAt=LocalDateTime.now();
 @Column(name="last_used_at") private LocalDateTime lastUsedAt;
}
