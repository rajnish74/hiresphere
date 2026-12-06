package com.hiresphere.feedback;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.ApplicationStatusHistory;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.candidate.repository.CandidateProfileRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.job.service.JobQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RejectionFeedbackService {

    private final JobApplicationRepository applicationRepository;
    private final CandidateProfileRepository profileRepository;
    private final JobQueryService jobQueryService;

    public record RejectionInsightsResponse(
            Long applicationId,
            String jobTitle,
            String companyName,
            String recruiterNote,
            int matchPercent,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> nextSteps
    ) {}

    @Transactional(readOnly = true)
    public RejectionInsightsResponse getInsights(Long candidateUserId, Long applicationId) {
        JobApplication app = applicationRepository.findByIdAndCandidateUserId(applicationId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Application not found"));

        if (app.getStatus() != ApplicationStatus.REJECTED) {
            throw new AppException(HttpStatus.CONFLICT, "Rejection insights are only available for closed applications");
        }

        String recruiterNote = app.getHistory().stream()
                .filter(h -> h.getToStatus() == ApplicationStatus.REJECTED)
                .map(ApplicationStatusHistory::getNote)
                .filter(n -> n != null && !n.isBlank() && !n.trim().toLowerCase().startsWith("fast-tracked to"))
                .reduce((first, second) -> second)
                .orElse(null);

        Map<String, String> jobSkills = jobQueryService.jobSkillMap(app.getJobId());
        Set<String> candidateSkillsLower = profileRepository.findByUserId(candidateUserId)
                .map(p -> p.getSkills().stream()
                        .map(s -> s.getName().trim().toLowerCase())
                        .collect(Collectors.toSet()))
                .orElse(Set.of());

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (Map.Entry<String, String> entry : jobSkills.entrySet()) {
            if (candidateSkillsLower.contains(entry.getKey().toLowerCase())) {
                matched.add(entry.getValue());
            } else {
                missing.add(entry.getValue());
            }
        }

        int total = jobSkills.size();
        int matchPercent = total == 0 ? 100 : (int) Math.round((matched.size() * 100.0) / total);

        List<String> nextSteps = new ArrayList<>();
        if (!missing.isEmpty()) {
            String topMissing = missing.stream().limit(3).collect(Collectors.joining(", "));
            nextSteps.add("Strengthen hands-on projects or add verified proof for: " + topMissing + ".");
        }
        nextSteps.add("Practice a targeted AI Mock Interview for " + app.getJobTitle() + " roles.");
        nextSteps.add("Earn a Verified Skill Badge to boost recruiter trust on future applications.");

        return new RejectionInsightsResponse(
                app.getId(),
                app.getJobTitle(),
                app.getCompanyName(),
                recruiterNote,
                matchPercent,
                matched,
                missing,
                nextSteps
        );
    }
}