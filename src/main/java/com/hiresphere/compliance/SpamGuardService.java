package com.hiresphere.compliance;

import com.hiresphere.job.entity.Job;
import com.hiresphere.job.entity.JobStatus;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.entity.CompanyStatus;
import com.hiresphere.recruiter.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class SpamGuardService {

    private static final Pattern SCAM_PATTERN = Pattern.compile(
            "(?i)(registration\\s+fee|pay\\s+to\\s+apply|security\\s+deposit|whatsapp\\s+only|earn\\s+daily|guaranteed\\s+job\\s+fee|processing\\s+fee)"
    );

    private final JobRepository jobRepository;
    private final CompanyRepository companyRepository;

    public record SpamFlag(
            String type,
            String severity,
            String title,
            String detail,
            Long targetId
    ) {}

    public record SpamGuardReport(
            int totalFlags,
            int highCount,
            int mediumCount,
            int lowCount,
            List<SpamFlag> flags
    ) {}

    @Transactional(readOnly = true)
    public SpamGuardReport scan() {
        List<Company> companies = companyRepository.findAll();
        Map<Long, String> companyNames = new HashMap<>();
        for (Company c : companies) {
            companyNames.put(c.getId(), c.getName());
        }

        List<Job> publishedJobs = jobRepository.findAll().stream()
                .filter(j -> j.getStatus() == JobStatus.PUBLISHED && !j.isHidden())
                .toList();

        List<SpamFlag> flags = new ArrayList<>();

        // 1. Scam / Suspicious Job Wording Check
        for (Job job : publishedJobs) {
            String combined = (job.getTitle() == null ? "" : job.getTitle()) + " "
                    + (job.getDescription() == null ? "" : job.getDescription());
            var matcher = SCAM_PATTERN.matcher(combined);
            if (matcher.find()) {
                flags.add(new SpamFlag(
                        "SCAM_KEYWORD",
                        "HIGH",
                        "Suspicious wording in \"" + job.getTitle() + "\"",
                        "Matched phrase \"" + matcher.group(1) + "\" at "
                                + companyNames.getOrDefault(job.getCompanyId(), "Company #" + job.getCompanyId()),
                        job.getId()
                ));
            }
        }

        // 2. Duplicate Published Jobs per Company
        Map<String, List<Job>> grouped = new HashMap<>();
        for (Job job : publishedJobs) {
            String key = job.getCompanyId() + "|" + (job.getTitle() == null ? "" : job.getTitle().trim().toLowerCase());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(job);
        }
        for (List<Job> dupes : grouped.values()) {
            if (dupes.size() >= 2) {
                Job first = dupes.get(0);
                flags.add(new SpamFlag(
                        "DUPLICATE_JOB",
                        "MEDIUM",
                        dupes.size() + " duplicate openings for \"" + first.getTitle() + "\"",
                        "Posted by " + companyNames.getOrDefault(first.getCompanyId(), "Company #" + first.getCompanyId())
                                + " — review to prevent spam flooding.",
                        first.getId()
                ));
            }
        }

        // 3. Approved Companies Missing Official Website
        for (Company c : companies) {
            if (c.getVerificationStatus() == CompanyStatus.APPROVED
                    && (c.getWebsite() == null || c.getWebsite().isBlank())) {
                flags.add(new SpamFlag(
                        "MISSING_DOMAIN",
                        "LOW",
                        "Approved company missing website: " + c.getName(),
                        "Verified organizations should maintain a valid corporate domain.",
                        c.getId()
                ));
            }
        }

        int high = (int) flags.stream().filter(f -> "HIGH".equals(f.severity())).count();
        int med = (int) flags.stream().filter(f -> "MEDIUM".equals(f.severity())).count();
        int low = (int) flags.stream().filter(f -> "LOW".equals(f.severity())).count();

        return new SpamGuardReport(flags.size(), high, med, low, flags);
    }
}