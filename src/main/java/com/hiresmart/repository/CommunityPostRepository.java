package com.hiresmart.repository;

import com.hiresmart.entity.CommunityPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface CommunityPostRepository extends JpaRepository<CommunityPost, Long> {
    Page<CommunityPost> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
    Page<CommunityPost> findAllByOrderByCreatedAtDesc(Pageable pageable);
    Page<CommunityPost> findByStatusAndAuthor_IdInOrderByCreatedAtDesc(String status, List<Long> authorIds, Pageable pageable);
    Page<CommunityPost> findByStatusAndIdInOrderByCreatedAtDesc(String status, List<Long> ids, Pageable pageable);
    List<CommunityPost> findTop10ByStatusAndAuthor_IdOrderByCreatedAtDesc(String status, Long authorId);
    long countByAuthor_IdAndCreatedAtAfter(Long authorId, LocalDateTime after);
}
