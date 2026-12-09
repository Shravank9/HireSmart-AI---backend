package com.hiresmart.repository;

import com.hiresmart.entity.CommunityPostSave;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CommunityPostSaveRepository extends JpaRepository<CommunityPostSave, Long> {
    long countByPost_Id(Long postId);
    boolean existsByPost_IdAndUser_Id(Long postId, Long userId);
    Optional<CommunityPostSave> findByPost_IdAndUser_Id(Long postId, Long userId);

    @Query("select s.post.id, count(s) from CommunityPostSave s where s.post.id in :postIds group by s.post.id")
    List<Object[]> countByPostIds(@Param("postIds") List<Long> postIds);

    @Query("select s.post.id from CommunityPostSave s where s.user.id = :userId and s.post.id in :postIds")
    List<Long> findSavedPostIds(@Param("userId") Long userId, @Param("postIds") List<Long> postIds);

    @Query("select s.post.id from CommunityPostSave s where s.user.id = :userId order by s.createdAt desc")
    List<Long> findAllSavedPostIdsByUser(@Param("userId") Long userId);
}
