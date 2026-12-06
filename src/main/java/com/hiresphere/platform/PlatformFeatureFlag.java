package com.hiresphere.platform;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "platform_feature_flags")
@Getter
@Setter
@NoArgsConstructor
public class PlatformFeatureFlag {

    @Id
    @Column(name = "flag_key", length = 60)
    private String flagKey;

    @Column(name = "label", nullable = false, length = 120)
    private String label;

    @Column(name = "description", nullable = false, length = 300)
    private String description;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "payload_text", length = 500)
    private String payloadText;

    @Column(name = "updated_by", length = 120)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}