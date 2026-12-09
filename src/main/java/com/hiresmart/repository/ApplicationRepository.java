package com.hiresmart.repository;

import com.hiresmart.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationRepository extends JpaRepository<Application, Long> {
    List<Application> findByCandidateId(Long candidateId);
    List<Application> findByJobId(Long jobId);
    Optional<Application> findByJobIdAndCandidateId(Long jobId, Long candidateId);
    long countByJobId(Long jobId);
    boolean existsByResumeId(Long resumeId);
    long countByJobCompanyId(Long companyId);
    long countByJobCompanyIdAndStatus(Long companyId, String status);
    List<Application> findByJobCompanyId(Long companyId);

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM Application a " +
           "WHERE a.resume.id = :resumeId AND a.job.recruiter.user.id = :userId")
    boolean existsByResumeIdAndRecruiterUserId(@Param("resumeId") Long resumeId,
                                               @Param("userId") Long userId);
}
