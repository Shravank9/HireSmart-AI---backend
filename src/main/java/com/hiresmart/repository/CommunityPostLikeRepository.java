package com.hiresmart.repository;

import com.hiresmart.entity.CommunityPostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CommunityPostLikeRepository extends JpaRepository<CommunityPostLike, Long> {
    long countByPost_Id(Long postId);
    boolean existsByPost_IdAndUser_Id(Long postId, Long userId);
    Optional<CommunityPostLike> findByPost_IdAndUser_Id(Long postId, Long userId);

    @Query("select l.post.id, count(l) from CommunityPostLike l where l.post.id in :postIds group by l.post.id")
    List<Object[]> countByPostIds(@Param("postIds") List<Long> postIds);

    @Query("select l.post.id from CommunityPostLike l where l.user.id = :userId and l.post.id in :postIds")
    List<Long> findLikedPostIds(@Param("userId") Long userId, @Param("postIds") List<Long> postIds);
}
