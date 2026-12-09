package com.hiresphere.auth.mfa;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.OptionalLong;

@Component
public class TotpGenerator {

    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int SECRET_BYTES = 20;          // 160-bit secret (RFC 4226 recommended for SHA-1)
    private static final long TIME_STEP_SECONDS = 30L;   // Standard 30-second TOTP window
    private static final int CODE_DIGITS = 6;
    private static final int MODULO = 1_000_000;         // 10^6 for 6-digit codes
    private static final int ALLOWED_DRIFT_STEPS = 1;    // Accept previous (-1), current (0), and next (+1) step

    private final SecureRandom secureRandom = new SecureRandom();

    public String generateSecret() {
        byte[] bytes = new byte[SECRET_BYTES];
        secureRandom.nextBytes(bytes);
        return encodeBase32(bytes);
    }

    public long currentTimeStep(Instant now) {
        return Math.floorDiv(now.getEpochSecond(), TIME_STEP_SECONDS);
    }

    public OptionalLong verifyCode(String base32Secret, String userCode, Instant now, Long lastUsedStep) {
        if(userCode == null) return OptionalLong.empty();
        String cleaned = userCode.replaceAll("[\\s-]+", "");
        if(!cleaned.matches("\\d{6}")) return OptionalLong.empty();
        byte[] secretBytes = decodeBase32(base32Secret);

        long currentStep = currentTimeStep(now);
        for (int delta = -ALLOWED_DRIFT_STEPS; delta <= ALLOWED_DRIFT_STEPS; delta++) {
            long candidateStep = currentStep + delta;
            if (lastUsedStep != null && candidateStep <= lastUsedStep) {
                continue;
            }
            String expected = generateCode(secretBytes, candidateStep);
            if (MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    cleaned.getBytes(StandardCharsets.UTF_8))) {
                return OptionalLong.of(candidateStep);
            }
        }
        return OptionalLong.empty();
    }

    public String generateCode(byte[] secretBytes, long timeStep) {
        try {
            byte[] counter = ByteBuffer.allocate(8).putLong(timeStep).array();
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secretBytes, "HmacSHA1"));
            byte[] hash = mac.doFinal(counter);

            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);

            int otp = binary % MODULO;
            return String.format("%0" + CODE_DIGITS + "d", otp);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to compute TOTP code", e);
        }
    }

    public String buildOtpAuthUri(String issuer, String accountEmail, String base32Secret) {
        String encodedIssuer = urlEncode(issuer);
        String encodedEmail = urlEncode(accountEmail);
        return "otpauth://totp/" + encodedIssuer + ":" + encodedEmail
                + "?secret=" + base32Secret
                + "&issuer=" + encodedIssuer
                + "&algorithm=SHA1&digits=" + CODE_DIGITS
                + "&period=" + TIME_STEP_SECONDS;
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    String encodeBase32(byte[] data) {
        StringBuilder out = new StringBuilder((data.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                int index = (buffer >> (bitsLeft - 5)) & 0x1F;
                out.append(BASE32_ALPHABET.charAt(index));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            int index = (buffer << (5 - bitsLeft)) & 0x1F;
            out.append(BASE32_ALPHABET.charAt(index));
        }
        return out.toString();
    }

    byte[] decodeBase32(String base32) {
        String normalized = base32.trim().toUpperCase().replaceAll("[\\s=-]+", "");
        byte[] out = new byte[(normalized.length() * 5) / 8];
        int buffer = 0;
        int bitsLeft = 0;
        int outIndex = 0;
        for (int i = 0; i < normalized.length(); i++) {
            int val = BASE32_ALPHABET.indexOf(normalized.charAt(i));
            if (val < 0) {
                throw new IllegalArgumentException("Invalid Base32 character in TOTP secret");
            }
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                out[outIndex++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return out;
    }


}
