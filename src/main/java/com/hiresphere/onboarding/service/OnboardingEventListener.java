package com.hiresphere.onboarding.service;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.event.ApplicationStatusChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OnboardingEventListener {

    private final OnboardingService onboardingService;

    @EventListener
    public void onApplicationStatusChanged(ApplicationStatusChangedEvent event) {
        if (event.to() != ApplicationStatus.HIRED) {
            return;
        }
        try {
            onboardingService.ensurePlanForHiredApplication(event.applicationId());
        } catch (Exception ex) {
            log.warn("Auto-provisioning onboarding plan failed for applicationId={}: {}",
                    event.applicationId(), ex.getMessage());
        }
    }
}