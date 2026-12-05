package com.hiresphere.interview.dto;

import com.hiresphere.interview.entity.Interview;
import com.hiresphere.interview.entity.InterviewSlot;
import com.hiresphere.interview.entity.InterviewStatus;

import java.time.Instant;
import java.util.List;

public record InterviewResponse(
        Long id,
        Long applicationId,
        String jobTitle,
        String candidateName,
        String roundTitle,
        String meetingLink,
        String notes,
        InterviewStatus status,
        Long confirmedSlotId,
        Instant createdAt,
        List<SlotResponse> slots
) {
    public record SlotResponse(
            Long id,
            Instant startsAt,
            Instant endsAt,
            boolean selected
    ) {
        public static SlotResponse from(InterviewSlot slot) {
            return new SlotResponse(slot.getId(), slot.getStartsAt(), slot.getEndsAt(), slot.isSelected());
        }
    }

    public static InterviewResponse from(Interview interview) {
        return new InterviewResponse(
                interview.getId(),
                interview.getApplicationId(),
                interview.getJobTitle(),
                interview.getCandidateName(),
                interview.getRoundTitle(),
                interview.getMeetingLink(),
                interview.getNotes(),
                interview.getStatus(),
                interview.getConfirmedSlotId(),
                interview.getCreatedAt(),
                interview.getSlots().stream().map(SlotResponse::from).toList()
        );
    }
}