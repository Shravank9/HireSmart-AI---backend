package com.hiresmart.repository;

import com.hiresmart.entity.CommunityComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CommunityCommentRepository extends JpaRepository<CommunityComment, Long> {
    List<CommunityComment> findByPost_IdAndPost_StatusOrderByCreatedAtAsc(Long postId, String postStatus);

    @Query("select c.post.id, count(c) from CommunityComment c where c.post.id in :postIds group by c.post.id")
    List<Object[]> countByPostIds(@Param("postIds") List<Long> postIds);
}
