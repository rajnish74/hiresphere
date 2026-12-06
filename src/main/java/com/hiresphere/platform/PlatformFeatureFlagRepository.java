package com.hiresphere.platform;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlatformFeatureFlagRepository extends JpaRepository<PlatformFeatureFlag, String> {
    List<PlatformFeatureFlag> findAllByOrderByFlagKeyAsc();
}