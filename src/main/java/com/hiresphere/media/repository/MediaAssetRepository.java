package com.hiresphere.media.repository;

import com.hiresphere.media.entity.MediaAsset;
import com.hiresphere.media.entity.MediaAssetId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, MediaAssetId> {
}