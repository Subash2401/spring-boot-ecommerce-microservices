package com.subash.userservice.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.subash.userservice.entity.Role;
import com.subash.userservice.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByUsername(String username);

	boolean existsByUsername(String username);

	@Query("SELECT COUNT(u) > 0 FROM User u JOIN u.roles r WHERE r = :role")
	boolean existsByRole(@Param("role") Role role);

	// Small UPDATEs, not save(user): save writes every column and could undo a password reset
	@Transactional
	@Modifying
	@Query("UPDATE User u SET u.failedLoginAttempts = :attempts, u.lockedUntil = :lockedUntil WHERE u.id = :id")
	int updateLoginFailures(@Param("id") Long id, @Param("attempts") int attempts,
			@Param("lockedUntil") LocalDateTime lockedUntil);

	@Transactional
	@Modifying
	@Query("UPDATE User u SET u.failedRecoveryAttempts = :attempts, u.recoveryLockedUntil = :lockedUntil WHERE u.id = :id")
	int updateRecoveryFailures(@Param("id") Long id, @Param("attempts") int attempts,
			@Param("lockedUntil") LocalDateTime lockedUntil);

	// Only while the checked code is still stored: this makes a code usable once
	@Transactional
	@Modifying
	@Query("""
			UPDATE User u SET u.password = :newPasswordHash, u.recoveryCodeHash = :newCodeHash,
			  u.failedRecoveryAttempts = 0, u.recoveryLockedUntil = null,
			  u.failedLoginAttempts = 0, u.lockedUntil = null
			WHERE u.id = :id AND u.recoveryCodeHash = :oldCodeHash
			""")
	int resetPassword(@Param("id") Long id, @Param("oldCodeHash") String oldCodeHash,
			@Param("newPasswordHash") String newPasswordHash, @Param("newCodeHash") String newCodeHash);

}
