package com.hiresphere.platform;

import com.hiresphere.admin.entity.AuditAction;
import com.hiresphere.admin.entity.AuditTargetType;
import com.hiresphere.admin.service.AuditService;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class PlatformFlagService {

    private final PlatformFeatureFlagRepository repository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final Map<String, PlatformFeatureFlag> cache = new ConcurrentHashMap<>();

    @Transactional(readOnly = true)
    public PlatformFlagDtos.FlagListResponse listAll() {
        List<PlatformFeatureFlag> all = repository.findAllByOrderByFlagKeyAsc();
        all.forEach(f -> cache.put(f.getFlagKey(), f));
        return new PlatformFlagDtos.FlagListResponse(
                all.stream().map(PlatformFlagDtos.FlagItem::from).toList()
        );
    }

    @Transactional(readOnly = true)
    public PlatformFlagDtos.PublicPlatformConfig getPublicConfig() {
        if (cache.isEmpty()) {
            repository.findAll().forEach(f -> cache.put(f.getFlagKey(), f));
        }
        PlatformFeatureFlag banner = cache.get("MAINTENANCE_BANNER");
        return new PlatformFlagDtos.PublicPlatformConfig(
                isEnabled("AI_MOCK_INTERVIEW"),
                isEnabled("AI_RESUME_SCAN"),
                isEnabled("AI_JD_GENERATOR"),
                isEnabled("AI_INTERVIEW_KIT"),
                banner != null && banner.isEnabled(),
                banner != null ? banner.getPayloadText() : null
        );
    }

    public boolean isEnabled(String flagKey) {
        PlatformFeatureFlag flag = cache.computeIfAbsent(flagKey,
                k -> repository.findById(k).orElse(null));
        return flag == null || flag.isEnabled();
    }

    public void requireEnabled(String flagKey, String featureLabel) {
        if (!isEnabled(flagKey)) {
            throw new AppException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    featureLabel + " is temporarily disabled by platform administrators."
            );
        }
    }

    @Transactional
    public PlatformFlagDtos.FlagItem update(
            Long adminUserId,
            String flagKey,
            PlatformFlagDtos.UpdateFlagRequest req
    ) {
        PlatformFeatureFlag flag = repository.findById(flagKey.trim().toUpperCase())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Feature flag not found: " + flagKey));

        if (req.enabled() != null) {
            flag.setEnabled(req.enabled());
        }
        if (req.payloadText() != null) {
            flag.setPayloadText(req.payloadText().isBlank() ? null : req.payloadText().trim());
        }

        String adminName = userRepository.findById(adminUserId)
                .map(u -> u.getFullName())
                .orElse("Admin");
        flag.setUpdatedBy(adminName);
        flag.setUpdatedAt(Instant.now());

        PlatformFeatureFlag saved = repository.save(flag);
        cache.put(saved.getFlagKey(), saved);

        String details = saved.getFlagKey() + " -> " + (saved.isEnabled() ? "ENABLED" : "DISABLED")
                + (saved.getPayloadText() != null ? " | " + saved.getPayloadText() : "");
        auditService.record(adminUserId, AuditAction.FEATURE_FLAG_UPDATED, AuditTargetType.PLATFORM, 0L, details);

        return PlatformFlagDtos.FlagItem.from(saved);
    }
}
