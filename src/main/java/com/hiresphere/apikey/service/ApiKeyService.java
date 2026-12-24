package com.hiresphere.apikey.service;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.tenant.TenantGuard;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ApiKeyService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> ALLOWED_SCOPES = Set.of("JOBS_READ", "APPLICATIONS_READ");
    private static final int MAX_ACTIVE_KEYS_PER_COMPANY = 10;

    private final JdbcTemplate jdbc;
    private final CompanyService companyService;
    private final TenantGuard tenantGuard;

    public record CreateApiKeyRequest(@NotBlank String name, List<String> scopes) {}

    public record ApiKeySummary(
            Long id,
            String name,
            String keyPrefix,
            List<String> scopes,
            long requestCount,
            Instant lastUsedAt,
            Instant revokedAt,
            Instant createdAt
    ) {}

    public record CreatedApiKeyResponse(
            ApiKeySummary key,
            String rawKey
    ) {}

    public record AuthenticatedKey(
            Long keyId,
            Long companyId,
            String companyName,
            String keyName,
            Set<String> scopes,
            long requestCount
    ) {}

    @Transactional
    public CreatedApiKeyResponse createKey(Long recruiterUserId, CreateApiKeyRequest req) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_API_KEY");

        Long activeCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM company_api_keys WHERE company_id = ? AND revoked_at IS NULL",
                Long.class, company.id());
        if (activeCount != null && activeCount >= MAX_ACTIVE_KEYS_PER_COMPANY) {
            throw new BadRequestException("Maximum of " + MAX_ACTIVE_KEYS_PER_COMPANY + " active API keys reached.");
        }

        String cleanName = req.name().trim();
        if (cleanName.length() > 80) {
            cleanName = cleanName.substring(0, 80);
        }

        Set<String> cleanScopes = new LinkedHashSet<>();
        if (req.scopes() != null) {
            for (String s : req.scopes()) {
                if (s != null) {
                    String up = s.trim().toUpperCase(Locale.ROOT);
                    if (ALLOWED_SCOPES.contains(up)) {
                        cleanScopes.add(up);
                    }
                }
            }
        }
        if (cleanScopes.isEmpty()) {
            cleanScopes.add("JOBS_READ");
        }

        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        String rawKey = "hs_live_" + HexFormat.of().formatHex(bytes);
        String prefix = rawKey.substring(0, 14) + "...";
        String hash = sha256Hex(rawKey);
        String scopesCsv = String.join(",", cleanScopes);

        KeyHolder kh = new GeneratedKeyHolder();
        final String finalName = cleanName;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("""
                    INSERT INTO company_api_keys (company_id, created_by, name, key_prefix, key_hash, scopes)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, company.id());
            ps.setLong(2, recruiterUserId);
            ps.setString(3, finalName);
            ps.setString(4, prefix);
            ps.setString(5, hash);
            ps.setString(6, scopesCsv);
            return ps;
        }, kh);

        Long id = kh.getKey() != null ? kh.getKey().longValue() : 0L;
        ApiKeySummary summary = new ApiKeySummary(
                id, cleanName, prefix, List.copyOf(cleanScopes), 0L, null, null, Instant.now()
        );
        return new CreatedApiKeyResponse(summary, rawKey);
    }

    @Transactional(readOnly = true)
    public List<ApiKeySummary> listKeys(Long recruiterUserId) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_API_KEY");

        return jdbc.query("""
                SELECT id, name, key_prefix, scopes, request_count, last_used_at, revoked_at, created_at
                FROM company_api_keys
                WHERE company_id = ?
                ORDER BY created_at DESC
                """, (rs, i) -> {
            Timestamp lastUsed = rs.getTimestamp("last_used_at");
            Timestamp revoked = rs.getTimestamp("revoked_at");
            Timestamp created = rs.getTimestamp("created_at");
            String csv = rs.getString("scopes");
            List<String> scopeList = (csv == null || csv.isBlank())
                    ? List.of()
                    : List.of(csv.split(","));
            return new ApiKeySummary(
                    rs.getLong("id"),
                    rs.getString("name"),
                    rs.getString("key_prefix"),
                    scopeList,
                    rs.getLong("request_count"),
                    lastUsed != null ? lastUsed.toInstant() : null,
                    revoked != null ? revoked.toInstant() : null,
                    created != null ? created.toInstant() : Instant.now()
            );
        }, company.id());
    }

    @Transactional
    public void revokeKey(Long recruiterUserId, Long keyId) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_API_KEY");

        int updated = jdbc.update("""
                UPDATE company_api_keys
                SET revoked_at = now()
                WHERE id = ? AND company_id = ? AND revoked_at IS NULL
                """, keyId, company.id());
        if (updated == 0) {
            throw new AppException(HttpStatus.NOT_FOUND, "Active API key not found.");
        }
    }

    @Transactional
    public AuthenticatedKey authenticate(String rawKey, String requiredScope) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Missing X-API-Key header.");
        }
        String hash = sha256Hex(rawKey.trim());

        List<AuthenticatedKey> found = jdbc.query("""
                SELECT k.id, k.company_id, c.name AS company_name, k.name AS key_name,
                       k.scopes, k.request_count, k.revoked_at
                FROM company_api_keys k
                JOIN companies c ON c.id = k.company_id
                WHERE k.key_hash = ?
                """, (rs, i) -> {
            if (rs.getTimestamp("revoked_at") != null) {
                throw new AppException(HttpStatus.UNAUTHORIZED, "This API key has been revoked.");
            }
            String csv = rs.getString("scopes");
            Set<String> scopes = (csv == null || csv.isBlank()) ? Set.of() : Set.of(csv.split(","));
            return new AuthenticatedKey(
                    rs.getLong("id"),
                    rs.getLong("company_id"),
                    rs.getString("company_name"),
                    rs.getString("key_name"),
                    scopes,
                    rs.getLong("request_count") + 1
            );
        }, hash);

        if (found.isEmpty()) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Invalid X-API-Key.");
        }

        AuthenticatedKey auth = found.getFirst();
        if (requiredScope != null && !auth.scopes().contains(requiredScope)) {
            throw new AppException(HttpStatus.FORBIDDEN, "API key lacks required scope: " + requiredScope);
        }

        jdbc.update("""
                UPDATE company_api_keys
                SET request_count = request_count + 1, last_used_at = now()
                WHERE id = ?
                """, auth.keyId());

        return auth;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
