package com.hiresphere.ai.coach;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CareerCoachMessageRepository extends JpaRepository<CareerCoachMessage, Long> {

    List<CareerCoachMessage> findTop20ByUserIdOrderByCreatedAtDesc(Long userId);

    void deleteByUserId(Long userId);
}