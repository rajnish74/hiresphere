package com.hiresphere.admin.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.dto.PageResponse;
import com.hiresphere.outbox.OutboxService;
import com.hiresphere.outbox.OutboxStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/outbox")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminOutboxController {

    private final OutboxService outboxService;

    @GetMapping
    public ApiResponse<PageResponse<OutboxService.OutboxEventDto>> list(
            @RequestParam(required = false) OutboxStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(outboxService.list(status, page, size));
    }

    @GetMapping("/stats")
    public ApiResponse<OutboxService.OutboxStats> stats() {
        return ApiResponse.ok(outboxService.stats());
    }

    @PostMapping("/{id}/replay")
    public ApiResponse<OutboxService.OutboxEventDto> replay(@PathVariable Long id) {
        return ApiResponse.ok(outboxService.replay(id));
    }

    public record ReplaySummary(int requeued) {}

    @PostMapping("/replay-dead")
    public ApiResponse<ReplaySummary> replayAllDead() {
        int count = outboxService.replayAllDead();
        return ApiResponse.ok(new ReplaySummary(count));
    }

}
