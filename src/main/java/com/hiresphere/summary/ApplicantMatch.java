package com.hiresphere.summary;

import com.hiresphere.match.JobFacts;
import com.hiresphere.match.MatchBreakdown;
import com.hiresphere.match.MatchCalculator;
import com.hiresphere.match.MatchInput;

import java.util.ArrayList;

public final class ApplicantMatch
{

    private ApplicantMatch() {
    }

    public static MatchBreakdown breakdown(JobFacts job, ApplicantFacts applicant) {
        return MatchCalculator.calculate(new MatchInput(new ArrayList<>(applicant.skillKeys()), job.skills(),
                applicant.experienceYears(), job.minYears(), job.maxYears(), applicant.location(), job.location(),
                job.workMode()));
    }
}