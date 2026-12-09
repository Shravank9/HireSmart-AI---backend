package com.hiresmart.repository;

import com.hiresmart.entity.UserFollow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserFollowRepository extends JpaRepository<UserFollow, Long> {
    Optional<UserFollow> findByFollower_IdAndFollowing_Id(Long followerId, Long followingId);
    boolean existsByFollower_IdAndFollowing_Id(Long followerId, Long followingId);
    long countByFollowing_Id(Long followingId);
    long countByFollower_Id(Long followerId);

    @Query("select f.following.id from UserFollow f where f.follower.id = :followerId")
    List<Long> findFollowingIds(@Param("followerId") Long followerId);
}
