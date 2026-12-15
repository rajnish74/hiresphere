package com.hiresphere.interview.repository;

import com.hiresphere.interview.entity.InterviewTranscriptSummary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InterviewTranscriptSummaryRepository
        extends JpaRepository<InterviewTranscriptSummary, Long> {

    Optional<InterviewTranscriptSummary> findByInterviewId(Long interviewId);
}