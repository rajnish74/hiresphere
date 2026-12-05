package com.hiresphere.user.repository;

import com.hiresphere.user.entity.Role;
import com.hiresphere.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query("select u.tokenVersion from User u where u.id = :id")
    Optional<Integer> findTokenVersionById(@Param("id") Long id);

    @Query("select u.role, count(u) from User u group by u.role")
    List<Object[]> countGroupedByRole();

    long countByEnabledFalse();

    long countByEmailVerifiedFalse();

    long countByCreatedAtAfter(Instant since);

    @Modifying
    @Query("""
        update User u
           set u.lastLoginAt = :now
         where u.id = :id
           and (u.lastLoginAt is null or u.lastLoginAt < :threshold)
        """)
    int touchLastLogin(@Param("id") Long id, @Param("now") Instant now, @Param("threshold") Instant threshold);

    long countByRoleAndEnabledTrue(Role role);

    @Query("select u.createdAt, u.role from User u where u.createdAt >= :since")
    List<Object[]> findCreatedAndRoleSince(@Param("since") Instant since);

}