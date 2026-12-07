package com.hiresphere.interviewroom.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.interview.entity.Interview;
import com.hiresphere.interview.entity.InterviewSlot;
import com.hiresphere.interview.entity.InterviewStatus;
import com.hiresphere.interview.repository.InterviewRepository;
import com.hiresphere.interviewroom.dto.RoomTicketResponse;
import com.hiresphere.interviewroom.dto.SignalMessageRequest;
import com.hiresphere.interviewroom.service.InterviewRoomHub;
import com.hiresphere.notification.stream.StreamTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Tag(name = "Live Interview Room", description = "WebRTC signaling and collaborative code pad for scheduled interviews")
@RestController
@RequestMapping("/api/v1/interview-rooms")
@RequiredArgsConstructor
public class InterviewRoomController {

    private final InterviewRepository interviewRepository;
    private final StreamTicketService tickets;
    private final InterviewRoomHub hub;

    @Operation(summary = "Authorize and issue a one-time signaling ticket for an interview room")
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @Transactional(readOnly = true)
    @PostMapping("/{roomKey}/ticket")
    public ApiResponse<RoomTicketResponse> issueTicket(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String roomKey
    ) {
        Long userId = Long.valueOf(jwt.getSubject());
        Interview iv = findAuthorizedInterview(roomKey, userId);

        if (iv.getStatus() == InterviewStatus.CANCELLED) {
            throw new BadRequestException("This interview has been cancelled.");
        }
        if (iv.getStatus() == InterviewStatus.COMPLETED) {
            throw new BadRequestException("This interview has already been completed.");
        }

        iv.getSlots().stream()
                .filter(InterviewSlot::isSelected)
                .findFirst()
                .ifPresent(slot -> {
                    Instant expiry = slot.getEndsAt().plus(Duration.ofMinutes(30));
                    if (Instant.now().isAfter(expiry)) {
                        throw new BadRequestException(
                                "This interview room has expired (ended more than 30 minutes ago)."
                        );
                    }
                });

        boolean isRecruiter = iv.getRecruiterUserId().equals(userId);
        String ticket = tickets.issue(userId);

        return ApiResponse.ok(new RoomTicketResponse(
                ticket,
                iv.getId(),
                iv.getRoundTitle(),
                iv.getJobTitle(),
                iv.getCandidateName(),
                isRecruiter ? "RECRUITER" : "CANDIDATE",
                isRecruiter
        ));
    }

    @Operation(summary = "Open SSE signaling stream for a live interview room")
    @GetMapping("/{roomKey}/events")
    public ResponseEntity<SseEmitter> events(@PathVariable String roomKey,
                                             @RequestParam(required = false) String ticket) {
        Optional<Interview> opt = resolveInterview(roomKey);
        if (opt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        Interview iv = opt.get();
        return tickets.redeem(ticket)
                .filter(userId -> iv.getRecruiterUserId().equals(userId) || iv.getCandidateUserId().equals(userId))
                .map(userId -> ResponseEntity.ok()
                        .cacheControl(CacheControl.noStore())
                        .header("X-Accel-Buffering", "no")
                        .body(hub.join(iv.getId(), userId)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    @Operation(summary = "Relay a WebRTC SDP/ICE signal or live code update to the other participant")
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @PostMapping("/{roomKey}/signal")
    public ApiResponse<Void> signal(@AuthenticationPrincipal Jwt jwt,
                                    @PathVariable String roomKey,
                                    @Valid @RequestBody SignalMessageRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());
        Interview iv = findAuthorizedInterview(roomKey, userId);
        hub.relay(iv.getId(), userId, request.type(), request.payload());
        return ApiResponse.ok(null);
    }

    private Optional<Interview> resolveInterview(String roomKey) {
        if (roomKey == null || roomKey.isBlank()) {
            return Optional.empty();
        }
        Optional<Interview> byCode = interviewRepository.findByRoomCode(roomKey.trim());
        if (byCode.isPresent()) {
            return byCode;
        }
        if (roomKey.matches("\\d+")) {
            return interviewRepository.findWithSlotsById(Long.valueOf(roomKey));
        }
        return Optional.empty();
    }

    private Interview findAuthorizedInterview(String roomKey, Long userId) {
        Interview iv = resolveInterview(roomKey)
                .orElseThrow(() -> new ResourceNotFoundException("Interview room not found"));
        boolean ok = iv.getRecruiterUserId().equals(userId) || iv.getCandidateUserId().equals(userId);
        if (!ok) {
            throw new ResourceNotFoundException("Interview room not found");
        }
        return iv;
    }
}