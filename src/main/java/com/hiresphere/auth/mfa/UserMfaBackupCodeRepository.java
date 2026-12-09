package com.hiresphere.auth.mfa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserMfaBackupCodeRepository extends JpaRepository<UserMfaBackupCode, Long> {

    Optional<UserMfaBackupCode> findFirstByUserIdAndCodeHashAndUsedAtIsNull(Long userId, String codeHash);

    long countByUserIdAndUsedAtIsNull(Long userId);

    void deleteByUserId(Long userId);
}