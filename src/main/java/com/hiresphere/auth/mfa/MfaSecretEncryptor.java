package com.hiresphere.auth.mfa;

import com.hiresphere.config.JwtProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * Encrypts TOTP secrets at rest using AES-256-GCM and hashes single-use backup codes with SHA-256.
 */
@Component
public class MfaSecretEncryptor {

    private static final String AES_GCM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;          // 96-bit IV (NIST recommended for GCM)
    private static final int GCM_TAG_BITS = 128;          // 128-bit authentication tag
    private static final String BACKUP_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // No 0/O/1/I/L

    private final SecretKey aesKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public MfaSecretEncryptor(
            @Value("${app.mfa.encryption-key:}") String configuredKey,
            JwtProperties jwtProperties) {
        String keyMaterial = (configuredKey != null && !configuredKey.isBlank())
                ? configuredKey
                : ("hiresphere-mfa-v1:" + jwtProperties.secret());
        this.aesKey = new SecretKeySpec(sha256Bytes(keyMaterial), "AES");
    }

    public String encrypt(String plainSecret) {
        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(AES_GCM);
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plainSecret.getBytes(StandardCharsets.UTF_8));

            ByteBuffer packed = ByteBuffer.allocate(iv.length + cipherText.length);
            packed.put(iv);
            packed.put(cipherText);
            return Base64.getEncoder().encodeToString(packed.array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to encrypt MFA secret", e);
        }
    }

    public String decrypt(String stored) {
        try {
            byte[] packed = Base64.getDecoder().decode(stored);
            if (packed.length <= GCM_IV_LENGTH) {
                throw new IllegalArgumentException("Corrupted MFA secret payload");
            }
            byte[] iv = new byte[GCM_IV_LENGTH];
            byte[] cipherText = new byte[packed.length - GCM_IV_LENGTH];
            System.arraycopy(packed, 0, iv, 0, GCM_IV_LENGTH);
            System.arraycopy(packed, GCM_IV_LENGTH, cipherText, 0, cipherText.length);

            Cipher cipher = Cipher.getInstance(AES_GCM);
            cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to decrypt MFA secret", e);
        }
    }

    public List<String> generateBackupCodes(int count) {
        List<String> codes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            StringBuilder sb = new StringBuilder(9);
            for (int c = 0; c < 8; c++) {
                if (c == 4) sb.append('-');
                sb.append(BACKUP_ALPHABET.charAt(secureRandom.nextInt(BACKUP_ALPHABET.length())));
            }
            codes.add(sb.toString());
        }
        return codes;
    }

    public String hashBackupCode(String rawCode) {
        String normalized = rawCode.trim().toUpperCase().replaceAll("[\\s-]+", "");
        return HexFormat.of().formatHex(sha256Bytes(normalized));
    }

    private byte[] sha256Bytes(String input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}