package com.hiresphere.messaging.repository;

import com.hiresphere.messaging.entity.ApplicationMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ApplicationMessageRepository extends JpaRepository<ApplicationMessage, Long> {

    List<ApplicationMessage> findByApplicationIdOrderByCreatedAtAsc(Long applicationId);

    @Modifying
    @Query("""
            UPDATE ApplicationMessage m
               SET m.readAt = :now
             WHERE m.applicationId = :applicationId
               AND m.senderUserId <> :viewerUserId
               AND m.readAt IS NULL
            """)
    int markOthersRead(@Param("applicationId") Long applicationId,
                       @Param("viewerUserId") Long viewerUserId,
                       @Param("now") Instant now);
}