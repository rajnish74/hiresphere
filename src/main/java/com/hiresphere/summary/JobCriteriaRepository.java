package com.hiresphere.summary;

import com.hiresphere.job.entity.Job;
import com.hiresphere.job.entity.WorkMode;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface JobCriteriaRepository extends Repository<Job, Long> {

    interface Criteria {
        WorkMode getWorkMode();

        Integer getMinExperienceYears();

        Integer getMaxExperienceYears();

        String getLocation();
    }

    @Query("""
            select j.workMode as workMode, j.minExperienceYears as minExperienceYears,
                   j.maxExperienceYears as maxExperienceYears, j.location as location
              from Job j where j.id = :jobId
            """)
    Optional<Criteria> findCriteria(@Param("jobId") Long jobId);
}