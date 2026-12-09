package com.hiresphere.auth.mfa;

import com.hiresphere.auth.dto.AuthResponse;
import com.hiresphere.auth.service.AuthService;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;

@Service
@RequiredArgsConstructor
public class MfaService {

    private static final String ISSUER = "HireSphere";
    private static final int BACKUP_CODE_COUNT = 8;

    private final UserRepository userRepository;
    private final UserMfaRepository mfaRepository;
    private final UserMfaBackupCodeRepository backupCodeRepository;
    private final TotpGenerator totp;
    private final MfaSecretEncryptor encryptor;
    private final MfaChallengeStore challengeStore;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;

    public record MfaStatus(boolean enabled, Instant enabledAt, long remainingBackupCodes) {}
    public record MfaSetup(String secret, String otpAuthUri) {}
    public record BackupCodes(List<String> codes) {}

    public MfaStatus status(Long userId) {
        return mfaRepository.findById(userId)
                .filter(UserMfa::isEnabled)
                .map(m -> new MfaStatus(true, m.getEnabledAt(),
                        backupCodeRepository.countByUserIdAndUsedAtIsNull(userId)))
                .orElse(new MfaStatus(false, null, 0));
    }

    @Transactional
    public MfaSetup setup(Long userId) {
        User user = getUser(userId);
        mfaRepository.findById(userId).ifPresent(existing -> {
            if (existing.isEnabled()) {
                throw new BadRequestException("2FA is already enabled on this account");
            }
        });

        String secret = totp.generateSecret();
        UserMfa mfa = mfaRepository.findById(userId)
                .orElseGet(() -> new UserMfa(userId, encryptor.encrypt(secret)));
        mfa.setEncryptedSecret(encryptor.encrypt(secret));
        mfa.setEnabled(false);
        mfa.setLastUsedStep(null);
        mfa.setUpdatedAt(Instant.now());
        mfaRepository.save(mfa);

        String uri = totp.buildOtpAuthUri(ISSUER, user.getEmail(), secret);
        return new MfaSetup(secret, uri);
    }

    @Transactional
    public BackupCodes enable(Long userId, String code) {
        UserMfa mfa = mfaRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("Start 2FA setup first"));
        if (mfa.isEnabled()) {
            throw new BadRequestException("2FA is already enabled");
        }

        String secret = encryptor.decrypt(mfa.getEncryptedSecret());
        OptionalLong matchedStep = totp.verifyCode(secret, code, Instant.now(), null);
        if (matchedStep.isEmpty()) {
            throw new BadRequestException("Invalid 6-digit authenticator code");
        }

        Instant now = Instant.now();
        mfa.setEnabled(true);
        mfa.setEnabledAt(now);
        mfa.setLastUsedStep(matchedStep.getAsLong());
        mfa.setUpdatedAt(now);
        mfaRepository.save(mfa);

        return new BackupCodes(replaceBackupCodes(userId));
    }

    @Transactional
    public AuthResponse verifyLogin(String challengeToken, String code) {
        Long userId = challengeStore.getUserId(challengeToken)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "2FA session expired. Please log in again."));

        UserMfa mfa = mfaRepository.findById(userId)
                .filter(UserMfa::isEnabled)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "2FA is not active for this account"));

        if (!verifyTotpOrBackup(mfa, code)) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Invalid authentication code");
        }

        challengeStore.delete(challengeToken);
        return authService.issueSessionForUser(userId);
    }

    @Transactional
    public void disable(Long userId, String password, String code) {
        User user = getUser(userId);
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Incorrect password");
        }

        UserMfa mfa = mfaRepository.findById(userId)
                .filter(UserMfa::isEnabled)
                .orElseThrow(() -> new BadRequestException("2FA is not enabled"));

        if (!verifyTotpOrBackup(mfa, code)) {
            throw new BadRequestException("Invalid authentication code");
        }

        backupCodeRepository.deleteByUserId(userId);
        mfaRepository.delete(mfa);
    }

    @Transactional
    public BackupCodes regenerateBackupCodes(Long userId, String code) {
        UserMfa mfa = mfaRepository.findById(userId)
                .filter(UserMfa::isEnabled)
                .orElseThrow(() -> new BadRequestException("2FA is not enabled"));

        String secret = encryptor.decrypt(mfa.getEncryptedSecret());
        OptionalLong matchedStep = totp.verifyCode(secret, code, Instant.now(), mfa.getLastUsedStep());
        if (matchedStep.isEmpty()) {
            throw new BadRequestException("Invalid 6-digit authenticator code");
        }

        mfa.setLastUsedStep(matchedStep.getAsLong());
        mfa.setUpdatedAt(Instant.now());
        mfaRepository.save(mfa);

        return new BackupCodes(replaceBackupCodes(userId));
    }

    private boolean verifyTotpOrBackup(UserMfa mfa, String code) {
        if (code == null || code.isBlank()) return false;

        String secret = encryptor.decrypt(mfa.getEncryptedSecret());
        OptionalLong matchedStep = totp.verifyCode(secret, code, Instant.now(), mfa.getLastUsedStep());
        if (matchedStep.isPresent()) {
            mfa.setLastUsedStep(matchedStep.getAsLong());
            mfa.setUpdatedAt(Instant.now());
            mfaRepository.save(mfa);
            return true;
        }

        String hash = encryptor.hashBackupCode(code);
        return backupCodeRepository.findFirstByUserIdAndCodeHashAndUsedAtIsNull(mfa.getUserId(), hash)
                .map(backup -> {
                    backup.setUsedAt(Instant.now());
                    backupCodeRepository.save(backup);
                    return true;
                })
                .orElse(false);
    }

    private List<String> replaceBackupCodes(Long userId) {
        backupCodeRepository.deleteByUserId(userId);
        List<String> plainCodes = encryptor.generateBackupCodes(BACKUP_CODE_COUNT);
        List<UserMfaBackupCode> rows = plainCodes.stream()
                .map(c -> new UserMfaBackupCode(userId, encryptor.hashBackupCode(c)))
                .toList();
        backupCodeRepository.saveAll(rows);
        return plainCodes;
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "User not found"));
    }
}