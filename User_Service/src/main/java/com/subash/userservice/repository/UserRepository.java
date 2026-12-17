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

	// Pass a normalized (lower-case) username, see UsernameRules.normalize
	Optional<User> findByUsername(String username);

	boolean existsByUsername(String username);

	@Query("SELECT COUNT(u) > 0 FROM User u JOIN u.roles r WHERE r = :role")
	boolean existsByRole(@Param("role") Role role);

	// The failed-attempt counters are written with these small UPDATEs instead of save(user).
	// save(user) would write EVERY column of a user loaded a moment earlier, so a wrong
	// password typed during a password reset could put the old password back.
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

	// Password reset in ONE statement, and only while the user still has the recovery code
	// that was just checked (oldCodeHash). Two resets with the same code at the same moment:
	// the first returns 1, the second finds the hash already replaced and returns 0.
	// That is what makes a recovery code usable only once. Also clears both lockouts.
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
