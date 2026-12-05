package com.hiresphere.candidate.ai;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface CandidateAiSettingsRepository extends JpaRepository<CandidateAiSettings, Long> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO candidate_ai_settings (user_id, allow_ai_review, updated_at)
            VALUES (:userId, :allow, :now)
            ON CONFLICT (user_id) DO UPDATE SET allow_ai_review = :allow, updated_at = :now
            """, nativeQuery = true)
    void upsert(@Param("userId") Long userId, @Param("allow") boolean allow, @Param("now") Instant now);
}