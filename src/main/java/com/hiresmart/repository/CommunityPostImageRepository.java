package com.hiresmart.repository;

import com.hiresmart.entity.CommunityPostImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CommunityPostImageRepository extends JpaRepository<CommunityPostImage, Long> {
    List<CommunityPostImage> findByPost_IdInOrderBySortOrderAscIdAsc(List<Long> postIds);
    List<CommunityPostImage> findByPost_IdOrderBySortOrderAscIdAsc(Long postId);
    Optional<CommunityPostImage> findByIdAndPost_Id(Long id, Long postId);
}
