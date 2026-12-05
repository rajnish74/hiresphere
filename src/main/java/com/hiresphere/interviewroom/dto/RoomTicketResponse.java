package com.hiresphere.interviewroom.dto;

public record RoomTicketResponse(
        String ticket,
        Long interviewId,
        String roundTitle,
        String jobTitle,
        String candidateName,
        String myRole,
        boolean initiator
) {
}