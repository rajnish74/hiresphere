package com.hiresphere.auth.mfa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "user_mfa")
@Getter
@Setter
@NoArgsConstructor
public class UserMfa {

    @Id
    private Long userId;

    @Column(nullable = false)
    private String encryptedSecret;

    @Column(nullable = false)
    private boolean enabled = false;

    private Long lastUsedStep;

    private Instant enabledAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public UserMfa(Long userId, String encryptedSecret) {
        this.userId = userId;
        this.encryptedSecret = encryptedSecret;
    }
}