package com.hiresmart.repository;

import com.hiresmart.entity.CommunityPostReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CommunityPostReportRepository extends JpaRepository<CommunityPostReport, Long> {
    Page<CommunityPostReport> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
    boolean existsByPost_IdAndReporter_Id(Long postId, Long reporterId);
    Optional<CommunityPostReport> findByIdAndStatus(Long id, String status);
}
