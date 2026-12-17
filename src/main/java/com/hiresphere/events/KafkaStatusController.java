package com.hiresphere.events;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.tenant.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Kafka Event Bus", description = "Apache Kafka KRaft event bus status & test publisher")
@RestController
@RequestMapping("/api/v1/recruiter/events")
@PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
@RequiredArgsConstructor
public class KafkaStatusController {

    public record KafkaBusStatusDto(
            boolean enabled,
            String topic,
            int recentConsumedCount,
            List<HiringDomainEvent> recentEvents
    ) {}

    private final HiringEventPublisher publisher;
    private final ObjectProvider<HiringEventConsumer> consumerProvider;

    @Operation(summary = "Inspect Kafka event bus status and recently consumed events")
    @GetMapping("/kafka-status")
    public ApiResponse<KafkaBusStatusDto> status() {
        HiringEventConsumer consumer = consumerProvider.getIfAvailable();
        List<HiringDomainEvent> recent = consumer == null ? List.of() : consumer.recent();
        return ApiResponse.ok(new KafkaBusStatusDto(
                publisher.isEnabled(),
                publisher.topic(),
                recent.size(),
                recent
        ));
    }

    @Operation(summary = "Publish a test hiring event to Apache Kafka")
    @PostMapping("/kafka-ping")
    public ApiResponse<HiringDomainEvent> ping(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        Long tenantId = TenantContext.companyId();
        return ApiResponse.ok(publisher.publish(
                "WORKSPACE_HEALTH_PING",
                tenantId,
                userId,
                tenantId,
                "Manual Kafka KRaft end-to-end event verification"
        ));
    }
}