package com.hiresphere.summary;

public interface ApplicantSource {

    ApplicantView load(Long recruiterId, Long applicationId);
}