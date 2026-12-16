package com.hiresphere.offer.service;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.event.ApplicationStatusChangedEvent;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.offer.dto.OfferDtos;
import com.hiresphere.offer.entity.JobOffer;
import com.hiresphere.offer.entity.OfferStatus;
import com.hiresphere.offer.repository.JobOfferRepository;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.user.repository.UserRepository;
import com.hiresphere.webhook.WebhookDispatcher;
import com.hiresphere.webhook.WebhookEventType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OfferService {

    private final JobOfferRepository offerRepository;
    private final JobApplicationRepository applicationRepository;
    private final CompanyRepository companyRepository;
    private final InAppNotificationService inAppNotifications;
    private final UserRepository userRepository;
    private final OfferLetterPdfGenerator pdfGenerator;
    private final OfferEmailService offerEmailService;
    private final WebhookDispatcher webhookDispatcher;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public OfferDtos.OfferResponse getForRecruiter(Long recruiterUserId, Long applicationId) {
        Company company = requireCompany(recruiterUserId);
        verifyRecruiterApplication(applicationId, company.getId());
        return offerRepository.findByApplicationIdAndCompanyId(applicationId, company.getId())
                .map(OfferDtos.OfferResponse::from)
                .orElse(null);
    }

    @Transactional
    public OfferDtos.OfferResponse sendOrRevise(
            Long recruiterUserId,
            Long applicationId,
            OfferDtos.SendOfferRequest req
    ) {
        Company company = requireCompany(recruiterUserId);
        JobApplication app = verifyRecruiterApplication(applicationId, company.getId());

        if (req.expiresAt().isBefore(LocalDate.now())) {
            throw new BadRequestException("Offer expiry date must be today or in the future");
        }
        if (app.getStatus() == ApplicationStatus.HIRED
                || app.getStatus() == ApplicationStatus.REJECTED
                || app.getStatus() == ApplicationStatus.WITHDRAWN) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Cannot send an offer for a " + app.getStatus() + " application");
        }
        if (app.getStatus() == ApplicationStatus.INTERVIEW) {
            app.transitionTo(ApplicationStatus.OFFER, recruiterUserId, "Official job offer extended");
            applicationRepository.save(app);
        } else if (app.getStatus() != ApplicationStatus.OFFER) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Move the candidate to Interview or Offer stage before sending a formal offer");
        }

        JobOffer offer = offerRepository.findByApplicationId(applicationId).orElseGet(JobOffer::new);
        if (offer.getId() != null && offer.getStatus() == OfferStatus.ACCEPTED) {
            throw new AppException(HttpStatus.CONFLICT, "This offer has already been accepted");
        }

        offer.setApplicationId(app.getId());
        offer.setCompanyId(company.getId());
        offer.setCandidateUserId(app.getCandidateUserId());
        offer.setJobTitle(app.getJobTitle());
        offer.setCompanyName(app.getCompanyName());
        offer.setCandidateName(app.getCandidateName());
        offer.setOfferedCtc(req.offeredCtc().trim());
        offer.setJoiningDate(req.joiningDate());
        offer.setWorkLocation(req.workLocation().trim());
        offer.setEmploymentType(req.employmentType().trim());
        offer.setExpiresAt(req.expiresAt());
        offer.setTermsNotes(req.termsNotes() != null && !req.termsNotes().isBlank() ? req.termsNotes().trim() : null);
        offer.setStatus(OfferStatus.SENT);
        offer.setSignedName(null);
        offer.setRespondedAt(null);
        offer.setDeclineReason(null);
        offer.setUpdatedAt(Instant.now());

        JobOffer saved = offerRepository.save(offer);

        inAppNotifications.create(
                app.getCandidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Official offer from " + app.getCompanyName(),
                app.getJobTitle() + " · " + saved.getOfferedCtc(),
                "Review and sign your offer before " + saved.getExpiresAt(),
                NotificationTarget.APPLICATION,
                app.getId()
        );

        byte[] pdf = pdfGenerator.generate(saved);
        userRepository.findById(app.getCandidateUserId())
                .ifPresent(u -> offerEmailService.sendOfferToCandidate(u.getEmail(), saved, pdf));

        webhookDispatcher.dispatch(saved.getCompanyId(), WebhookEventType.OFFER_SENT, Map.of(
                "offerId", saved.getId(),
                "applicationId", saved.getApplicationId(),
                "candidateName", saved.getCandidateName(),
                "jobTitle", saved.getJobTitle(),
                "offeredCtc", saved.getOfferedCtc()
        ));
        return OfferDtos.OfferResponse.from(saved);
    }

    @Transactional
    public OfferDtos.OfferResponse revoke(Long recruiterUserId, Long applicationId) {
        Company company = requireCompany(recruiterUserId);
        JobOffer offer = offerRepository.findByApplicationIdAndCompanyId(applicationId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "No offer found for this application"));

        if (offer.getStatus() == OfferStatus.ACCEPTED) {
            throw new AppException(HttpStatus.CONFLICT, "Accepted offers cannot be revoked");
        }
        offer.setStatus(OfferStatus.REVOKED);
        offer.setUpdatedAt(Instant.now());
        return OfferDtos.OfferResponse.from(offerRepository.save(offer));
    }

    @Transactional(readOnly = true)
    public OfferDtos.OfferResponse getForCandidate(Long candidateUserId, Long applicationId) {
        applicationRepository.findByIdAndCandidateUserId(applicationId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Application not found"));
        return offerRepository.findByApplicationIdAndCandidateUserId(applicationId, candidateUserId)
                .map(OfferDtos.OfferResponse::from)
                .orElse(null);
    }


    @Transactional
    public OfferDtos.OfferResponse accept(
            Long candidateUserId,
            Long applicationId,
            String signedName
    ) {
        JobApplication app = applicationRepository.findByIdAndCandidateUserId(applicationId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Application not found"));

        JobOffer offer = offerRepository.findByApplicationIdAndCandidateUserId(applicationId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "No offer found"));

        if (offer.getStatus() != OfferStatus.SENT) {
            throw new AppException(HttpStatus.CONFLICT, "This offer is no longer open for acceptance");
        }

        if (LocalDate.now().isAfter(offer.getExpiresAt())) {
            throw new AppException(HttpStatus.CONFLICT, "This offer has expired");
        }

        offer.setStatus(OfferStatus.ACCEPTED);
        offer.setSignedName(signedName.trim());
        offer.setRespondedAt(Instant.now());
        offer.setUpdatedAt(Instant.now());

        JobOffer saved = offerRepository.save(offer);

        if (app.getStatus() == ApplicationStatus.OFFER) {
            app.transitionTo(
                    ApplicationStatus.HIRED,
                    candidateUserId,
                    "Offer digitally signed and accepted by " + signedName.trim()
            );

            applicationRepository.save(app);

            eventPublisher.publishEvent(new ApplicationStatusChangedEvent(
                    app.getId(),
                    app.getCompanyId(),
                    app.getCandidateUserId(),
                    app.getCandidateName(),
                    app.getJobTitle(),
                    app.getCompanyName(),
                    ApplicationStatus.OFFER,
                    ApplicationStatus.HIRED,
                    "Offer digitally signed and accepted by " + signedName.trim(),
                    true
            ));
        }

        companyRepository.findById(offer.getCompanyId()).ifPresent(company ->
                inAppNotifications.create(
                        company.getOwnerId(),
                        NotificationType.APPLICATION_STATUS_CHANGED,
                        offer.getCandidateName() + " accepted your offer!",
                        offer.getJobTitle() + " · Signed by " + saved.getSignedName(),
                        "Candidate has been moved to HIRED.",
                        NotificationTarget.APPLICATION,
                        app.getId()
                )
        );

        byte[] signedPdf = pdfGenerator.generate(saved);

        companyRepository.findById(offer.getCompanyId())
                .flatMap(c -> userRepository.findById(c.getOwnerId()))
                .ifPresent(owner -> offerEmailService.sendOfferAcceptedToRecruiter(owner.getEmail(), saved, signedPdf));

        userRepository.findById(offer.getCandidateUserId())
                .ifPresent(candidate -> offerEmailService.sendSignedCopyToCandidate(candidate.getEmail(), saved, signedPdf));

        webhookDispatcher.dispatch(saved.getCompanyId(), WebhookEventType.OFFER_ACCEPTED, Map.of(
                "offerId", saved.getId(),
                "applicationId", saved.getApplicationId(),
                "candidateName", saved.getCandidateName(),
                "jobTitle", saved.getJobTitle(),
                "signedName", saved.getSignedName()
        ));

        return OfferDtos.OfferResponse.from(saved);
    }


    @Transactional
    public OfferDtos.OfferResponse decline(Long candidateUserId, Long applicationId, String reason) {
        JobApplication app = applicationRepository.findByIdAndCandidateUserId(applicationId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Application not found"));
        JobOffer offer = offerRepository.findByApplicationIdAndCandidateUserId(applicationId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "No offer found"));

        if (offer.getStatus() != OfferStatus.SENT) {
            throw new AppException(HttpStatus.CONFLICT, "This offer is no longer open");
        }

        offer.setStatus(OfferStatus.DECLINED);
        offer.setDeclineReason(reason != null && !reason.isBlank() ? reason.trim() : null);
        offer.setRespondedAt(Instant.now());
        offer.setUpdatedAt(Instant.now());
        JobOffer saved = offerRepository.save(offer);

        companyRepository.findById(offer.getCompanyId()).ifPresent(company ->
                inAppNotifications.create(
                        company.getOwnerId(),
                        NotificationType.APPLICATION_STATUS_CHANGED,
                        offer.getCandidateName() + " declined the offer",
                        offer.getJobTitle(),
                        saved.getDeclineReason() != null ? "Reason: " + saved.getDeclineReason() : "No reason provided",
                        NotificationTarget.APPLICATION,
                        app.getId()
                )
        );

        webhookDispatcher.dispatch(saved.getCompanyId(), WebhookEventType.OFFER_DECLINED, Map.of(
                "offerId", saved.getId(),
                "applicationId", saved.getApplicationId(),
                "candidateName", saved.getCandidateName(),
                "jobTitle", saved.getJobTitle(),
                "reason", saved.getDeclineReason() != null ? saved.getDeclineReason() : ""
        ));
        return OfferDtos.OfferResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public byte[] generatePdfForRecruiter(Long recruiterUserId, Long applicationId) {
        Company company = requireCompany(recruiterUserId);
        JobOffer offer = offerRepository.findByApplicationIdAndCompanyId(applicationId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "No offer found"));
        return pdfGenerator.generate(offer);
    }

    @Transactional(readOnly = true)
    public byte[] generatePdfForCandidate(Long candidateUserId, Long applicationId) {
        JobOffer offer = offerRepository.findByApplicationIdAndCandidateUserId(applicationId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "No offer found"));
        return pdfGenerator.generate(offer);
    }

    private Company requireCompany(Long recruiterUserId) {
        return companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Company profile required"));
    }

    private JobApplication verifyRecruiterApplication(Long applicationId, Long companyId) {
        return applicationRepository.findByIdAndCompanyId(applicationId, companyId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Application not found for your company"));
    }
}