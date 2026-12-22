package com.hiresphere.subscription.service;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.events.HiringEventPublisher;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.subscription.dto.*;
import com.hiresphere.subscription.entity.CompanySubscription;
import com.hiresphere.subscription.entity.SubscriptionEvent;
import com.hiresphere.subscription.entity.SubscriptionPlan;
import com.hiresphere.subscription.repository.CompanySubscriptionRepository;
import com.hiresphere.subscription.repository.SubscriptionEventRepository;
import com.hiresphere.tenant.TenantGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final CompanySubscriptionRepository subscriptionRepo;
    private final SubscriptionEventRepository eventRepo;
    private final CompanyService companyService;
    private final TenantGuard tenantGuard;
    private final JdbcTemplate jdbcTemplate;
    private final HiringEventPublisher eventPublisher;


    @org.springframework.beans.factory.annotation.Value("${app.billing.allow-test-plan-upgrades:true}")
    private boolean allowTestPlanUpgrades = true;

    @Transactional(readOnly = true)
    public void assertCanAddSeat(Long companyId) {
        CompanySubscription sub = subscriptionRepo.findByCompanyId(companyId).orElse(null);
        int maxSeats = sub != null ? sub.getMaxTeamSeats() : SubscriptionPlan.FREE.maxTeamSeats();
        String planCode = sub != null ? sub.getPlanCode() : SubscriptionPlan.FREE.name();

        int usedSeats = 1 + queryCount("SELECT COUNT(*) FROM company_team_members WHERE company_id = ?", companyId);

        if (usedSeats >= maxSeats) {
            throw new AppException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Team seat limit reached (" + usedSeats + "/" + maxSeats + " on " + planCode
                            + " plan). Upgrade your plan in Settings -> Billing & Plan to invite more members.");
        }
    }

    @Transactional(readOnly = true)
    public void assertCanPublishJob(Long companyId) {
        CompanySubscription sub = subscriptionRepo.findByCompanyId(companyId).orElse(null);
        int maxActiveJobs = sub != null ? sub.getMaxActiveJobs() : SubscriptionPlan.FREE.maxActiveJobs();
        String planCode = sub != null ? sub.getPlanCode() : SubscriptionPlan.FREE.name();

        int activeJobs = queryCount(
                "SELECT COUNT(*) FROM jobs WHERE company_id = ? AND status = 'PUBLISHED' AND deleted = FALSE",
                companyId);

        if (activeJobs >= maxActiveJobs) {
            throw new AppException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Active job limit reached (" + activeJobs + "/" + maxActiveJobs
                            + " on " + planCode + " plan). Upgrade your plan in Settings -> Billing & Plan to publish more jobs."
            );
        }
    }

    @Transactional
    public SubscriptionOverviewDto getOverview(Long recruiterUserId) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_SUBSCRIPTION");

        CompanySubscription sub = subscriptionRepo.findByCompanyId(company.id())
                .orElseGet(() -> provisionFree(company.id(), recruiterUserId));

        return toOverview(company.id(), company.name(), sub);
    }


    @Transactional
    public SubscriptionOverviewDto changePlan(Long recruiterUserId, ChangePlanRequest req) {

        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_SUBSCRIPTION");

        SubscriptionPlan targetPlan;

        try {
            targetPlan = SubscriptionPlan.valueOf(
                    req.planCode().trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unsupported plan code: " + req.planCode());
        }

        String cycle = req.billingCycle().trim().toUpperCase(Locale.ROOT);

        if (!"MONTHLY".equals(cycle) && !"YEARLY".equals(cycle)) {
            throw new BadRequestException("Billing cycle must be MONTHLY or YEARLY.");
        }

        if (targetPlan != SubscriptionPlan.FREE && !allowTestPlanUpgrades) {
            throw new AppException(
                    HttpStatus.PAYMENT_REQUIRED,
                    "Paid plans require payment, which is not enabled yet. Please contact support to upgrade."
            );
        }

        CompanySubscription sub = subscriptionRepo.findByCompanyId(company.id())
                .orElseGet(() -> provisionFree(company.id(), recruiterUserId));

        String previousPlan = sub.getPlanCode();
        int chargedInr = targetPlan.priceFor(cycle);
        Instant now = Instant.now();

        sub.setPlanCode(targetPlan.name());
        sub.setStatus("ACTIVE");
        sub.setBillingCycle(cycle);
        sub.setPriceInr(chargedInr);
        sub.setMaxActiveJobs(targetPlan.maxActiveJobs());
        sub.setMaxTeamSeats(targetPlan.maxTeamSeats());
        sub.setMaxMonthlyAiCredits(targetPlan.maxMonthlyAiCredits());
        sub.setTestMode(true);

        sub.setRenewsAt(targetPlan == SubscriptionPlan.FREE
                ? null
                : now.plus("YEARLY".equals(cycle) ? 365 : 30, ChronoUnit.DAYS));

        sub.setUpdatedAt(now);

        CompanySubscription saved = subscriptionRepo.save(sub);

        SubscriptionEvent event = new SubscriptionEvent();
        event.setCompanyId(company.id());
        event.setFromPlan(previousPlan);
        event.setToPlan(targetPlan.name());
        event.setBillingCycle(cycle);
        event.setAmountInr(chargedInr);
        event.setNote("Test-mode plan switch: " + previousPlan + " → " + targetPlan.name());
        event.setActorUserId(recruiterUserId);
        event.setCreatedAt(now);

        eventRepo.save(event);

        eventPublisher.publish(
                "SUBSCRIPTION_PLAN_CHANGED",
                company.id(),
                recruiterUserId,
                saved.getId(),
                "Plan switched: " + previousPlan + " -> " + targetPlan.name() + " (" + cycle + ")"
        );

        return toOverview(company.id(), company.name(), saved);
    }

    @Transactional
    public void activatePaidPlan(Long companyId, Long actorUserId, SubscriptionPlan targetPlan, String cycle, String paymentRef) {
        CompanySubscription sub = subscriptionRepo.findByCompanyId(companyId)
                .orElseGet(() -> provisionFree(companyId, actorUserId));

        String previousPlan = sub.getPlanCode();
        int chargedInr = targetPlan.priceFor(cycle);
        Instant now = Instant.now();

        sub.setPlanCode(targetPlan.name());
        sub.setStatus("ACTIVE");
        sub.setBillingCycle(cycle);
        sub.setPriceInr(chargedInr);
        sub.setMaxActiveJobs(targetPlan.maxActiveJobs());
        sub.setMaxTeamSeats(targetPlan.maxTeamSeats());
        sub.setMaxMonthlyAiCredits(targetPlan.maxMonthlyAiCredits());
        sub.setTestMode(true);
        sub.setRenewsAt(now.plus("YEARLY".equals(cycle) ? 365 : 30, ChronoUnit.DAYS));
        sub.setUpdatedAt(now);
        CompanySubscription saved = subscriptionRepo.save(sub);

        SubscriptionEvent event = new SubscriptionEvent();
        event.setCompanyId(companyId);
        event.setFromPlan(previousPlan);
        event.setToPlan(targetPlan.name());
        event.setBillingCycle(cycle);
        event.setAmountInr(chargedInr);
        event.setNote("Razorpay payment verified (" + paymentRef + "): " + previousPlan + " -> " + targetPlan.name());
        event.setActorUserId(actorUserId);
        event.setCreatedAt(now);
        eventRepo.save(event);

        eventPublisher.publish(
                "SUBSCRIPTION_PLAN_CHANGED",
                companyId,
                actorUserId,
                saved.getId(),
                "Paid upgrade via Razorpay (" + paymentRef + "): " + previousPlan + " -> " + targetPlan.name()
        );
    }


    private CompanySubscription provisionFree(Long companyId, Long actorUserId) {
        SubscriptionPlan free = SubscriptionPlan.FREE;
        CompanySubscription fresh = new CompanySubscription();
        fresh.setCompanyId(companyId);
        fresh.setPlanCode(free.name());
        fresh.setStatus("ACTIVE");
        fresh.setBillingCycle("MONTHLY");
        fresh.setPriceInr(0);
        fresh.setMaxActiveJobs(free.maxActiveJobs());
        fresh.setMaxTeamSeats(free.maxTeamSeats());
        fresh.setMaxMonthlyAiCredits(free.maxMonthlyAiCredits());
        fresh.setTestMode(true);
        CompanySubscription saved = subscriptionRepo.save(fresh);

        SubscriptionEvent event = new SubscriptionEvent();
        event.setCompanyId(companyId);
        event.setFromPlan(null);
        event.setToPlan(free.name());
        event.setBillingCycle("MONTHLY");
        event.setAmountInr(0);
        event.setNote("Workspace provisioned on Starter Free plan");
        event.setActorUserId(actorUserId);
        eventRepo.save(event);

        return saved;
    }

    private SubscriptionOverviewDto toOverview(Long companyId, String companyName, CompanySubscription sub) {
        SubscriptionPlan activePlan = SubscriptionPlan.valueOf(sub.getPlanCode());

        int activeJobs = queryCount(
                "SELECT COUNT(*) FROM jobs WHERE company_id = ? AND status = 'PUBLISHED' AND deleted = FALSE",
                companyId);
        int applications = queryCount("SELECT COUNT(*) FROM applications WHERE company_id = ?", companyId);
        int interviews = queryCount(
                "SELECT COUNT(*) FROM interviews i JOIN applications a ON a.id = i.application_id WHERE a.company_id = ?",
                companyId);

        List<PlanOptionDto> plans = Arrays.stream(SubscriptionPlan.values())
                .map(p -> new PlanOptionDto(
                        p.name(), p.displayName(), p.tagline(),
                        p.monthlyPriceInr(), p.yearlyMonthlyPriceInr(),
                        p.maxActiveJobs(), p.maxTeamSeats(), p.maxMonthlyAiCredits(),
                        p.features()))
                .toList();

        List<SubscriptionEventDto> history = eventRepo.findTop10ByCompanyIdOrderByCreatedAtDesc(companyId)
                .stream()
                .map(e -> new SubscriptionEventDto(
                        e.getId(), e.getFromPlan(), e.getToPlan(),
                        e.getBillingCycle(), e.getAmountInr(), e.getNote(), e.getCreatedAt()))
                .toList();

        return new SubscriptionOverviewDto(
                companyId,
                companyName,
                sub.getPlanCode(),
                activePlan.displayName(),
                sub.getStatus(),
                sub.getBillingCycle(),
                sub.getPriceInr(),
                sub.isTestMode(),
                sub.getMaxActiveJobs(),
                sub.getMaxTeamSeats(),
                sub.getMaxMonthlyAiCredits(),
                activeJobs,
                applications,
                interviews,
                sub.getRenewsAt(),
                sub.getUpdatedAt(),
                plans,
                history
        );
    }

    private int queryCount(String sql, Long companyId) {
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, companyId);
        return count == null ? 0 : count;
    }
}