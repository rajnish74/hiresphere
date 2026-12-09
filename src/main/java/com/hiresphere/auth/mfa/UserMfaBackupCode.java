package com.hiresphere.auth.mfa;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "user_mfa_backup_codes")
@Getter
@Setter
@NoArgsConstructor
public class UserMfaBackupCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 64)
    private String codeHash;

    private Instant usedAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public UserMfaBackupCode(Long userId, String codeHash) {
        this.userId = userId;
        this.codeHash = codeHash;
    }
}