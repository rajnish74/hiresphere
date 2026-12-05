package com.hiresphere.summary;

import com.hiresphere.match.JobFacts;

public record ApplicantView(JobFacts job, ApplicantFacts applicant) {
}