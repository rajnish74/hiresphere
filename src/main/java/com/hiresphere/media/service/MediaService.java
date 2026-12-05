package com.hiresphere.media.service;

import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.storage.FileStorageService;
import com.hiresphere.media.entity.MediaAsset;
import com.hiresphere.media.entity.MediaAssetId;
import com.hiresphere.media.repository.MediaAssetRepository;
import com.hiresphere.recruiter.service.CompanyService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MediaService {

    public static final String TYPE_USER_AVATAR = "USER_AVATAR";
    public static final String TYPE_COMPANY_LOGO = "COMPANY_LOGO";
    private static final long MAX_BYTES = 2L * 1024 * 1024; // 2 MB

    private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.of(
            "image/png", "png",
            "image/jpeg", "jpg",
            "image/webp", "webp"
    );

    public record LoadedMedia(Resource resource, String contentType) {
    }

    private final MediaAssetRepository repository;
    private final FileStorageService storage;
    private final CompanyService companyService;

    @Transactional
    public String uploadUserAvatar(Long userId, MultipartFile file) {
        saveMedia(TYPE_USER_AVATAR, userId, file);
        return "/api/v1/public/media/avatar/" + userId + "?v=" + Instant.now().toEpochMilli();
    }

    @Transactional
    public void deleteUserAvatar(Long userId) {
        deleteMedia(TYPE_USER_AVATAR, userId);
    }

    @Transactional
    public String uploadCompanyLogo(Long recruiterUserId, MultipartFile file) {
        Long companyId = companyService.getOwnCompanySummary(recruiterUserId).id();
        saveMedia(TYPE_COMPANY_LOGO, companyId, file);
        return "/api/v1/public/media/company-logo/" + companyId + "?v=" + Instant.now().toEpochMilli();
    }

    @Transactional(readOnly = true)
    public Optional<LoadedMedia> load(String ownerType, Long ownerId) {
        return repository.findById(new MediaAssetId(ownerType, ownerId))
                .map(asset -> new LoadedMedia(storage.load(asset.getStorageKey()), asset.getContentType()));
    }

    private void saveMedia(String ownerType, Long ownerId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please choose an image file.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Image must be 2 MB or smaller.");
        }
        String ct = file.getContentType() != null ? file.getContentType().toLowerCase() : "";
        String ext = ALLOWED_CONTENT_TYPES.get(ct);
        if (ext == null) {
            throw new BadRequestException("Only PNG, JPEG, or WebP images are supported.");
        }

        String newKey;
        try {
            newKey = storage.store(file.getInputStream(), ext);
        } catch (IOException e) {
            throw new BadRequestException("Could not store uploaded image.");
        }

        MediaAssetId id = new MediaAssetId(ownerType, ownerId);
        Optional<MediaAsset> existing = repository.findById(id);
        String oldKey = existing.map(MediaAsset::getStorageKey).orElse(null);

        MediaAsset asset = existing.orElseGet(MediaAsset::new);
        asset.setOwnerType(ownerType);
        asset.setOwnerId(ownerId);
        asset.setStorageKey(newKey);
        asset.setContentType(ct);
        asset.setUpdatedAt(Instant.now());
        repository.save(asset);

        if (oldKey != null) {
            storage.deleteQuietly(oldKey);
        }
    }

    private void deleteMedia(String ownerType, Long ownerId) {
        MediaAssetId id = new MediaAssetId(ownerType, ownerId);
        repository.findById(id).ifPresent(asset -> {
            repository.delete(asset);
            storage.deleteQuietly(asset.getStorageKey());
        });
    }
}