package com.hiresmart.repository;

import com.hiresmart.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByGoogleSubject(String googleSubject);
    boolean existsByEmail(String email);
    long countByRole(String role);
    java.util.List<User> findByRole(String role);
    java.util.List<User> findTop5ByOrderByCreatedAtDesc();
}
