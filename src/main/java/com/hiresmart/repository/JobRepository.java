package com.hiresmart.repository;

import com.hiresmart.entity.Job;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {
    List<Job> findByStatus(String status);
    List<Job> findByStatusAndApprovalStatus(String status, String approvalStatus);
    List<Job> findByApprovalStatus(String approvalStatus);
    @Query("SELECT j FROM Job j WHERE " +
           "(j.approvalStatus = 'PENDING_APPROVAL' OR j.approvalStatus = 'PENDING' OR j.status = 'PENDING') " +
           "AND j.approvalStatus <> 'APPROVED' AND j.approvalStatus <> 'REJECTED' AND j.status <> 'REJECTED'")
    List<Job> findPendingApprovalJobs();
    List<Job> findByCompanyId(Long companyId);
    List<Job> findByCompanyIdAndStatusAndApprovalStatus(Long companyId, String status, String approvalStatus);
    List<Job> findByRecruiterId(Long recruiterId);

    @Query("SELECT j FROM Job j WHERE j.recruiter.user.id = :userId")
    List<Job> findByRecruiterUserId(@Param("userId") Long userId);

    @Query("SELECT j FROM Job j WHERE j.status = 'ACTIVE' AND j.approvalStatus = 'APPROVED' AND (" +
           "LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.description) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.location) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.requiredSkills) LIKE LOWER(CONCAT('%', :query, '%')))")
    List<Job> searchActiveJobs(@Param("query") String query);

    long countByCompanyId(Long companyId);
    long countByApprovalStatus(String approvalStatus);
    long countByStatus(String status);
    List<Job> findTop5ByOrderByCreatedAtDesc();
}
