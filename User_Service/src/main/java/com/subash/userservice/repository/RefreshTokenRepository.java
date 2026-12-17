package com.subash.userservice.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.subash.userservice.entity.RefreshToken;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	// Atomic use-once: of two concurrent refreshes only one gets 1
	@Modifying
	@Query("UPDATE RefreshToken t SET t.revoked = true WHERE t.id = :id AND t.revoked = false")
	int markUsed(@Param("id") Long id);

	@Modifying
	@Query("UPDATE RefreshToken t SET t.revoked = true WHERE t.familyId = :familyId AND t.revoked = false")
	int revokeFamily(@Param("familyId") String familyId);

	@Modifying
	@Query("UPDATE RefreshToken t SET t.revoked = true WHERE t.userId = :userId AND t.revoked = false")
	int revokeAllForUser(@Param("userId") Long userId);

	// refresh_tokens has no foreign key to users
	@Modifying
	@Query("DELETE FROM RefreshToken t WHERE t.userId = :userId")
	int deleteAllForUser(@Param("userId") Long userId);

	@Modifying
	@Query("DELETE FROM RefreshToken t WHERE t.familyExpiresAt < :before")
	int deleteByFamilyExpiresAtBefore(@Param("before") LocalDateTime before);
}
