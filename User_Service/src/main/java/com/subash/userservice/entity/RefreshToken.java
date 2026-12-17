package com.subash.userservice.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Only the SHA-256 hash is stored; one login = one family
@Entity
@Table(name = "refresh_tokens", indexes = { @Index(name = "idx_refresh_family", columnList = "familyId"),
		@Index(name = "idx_refresh_family_expires", columnList = "familyExpiresAt"),
		@Index(name = "idx_refresh_user", columnList = "userId") })
@Getter
@Setter
@NoArgsConstructor
public class RefreshToken {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false, unique = true, length = 64)
	private String tokenHash;

	@Column(nullable = false, length = 36)
	private String familyId;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	@Column(nullable = false)
	private LocalDateTime expiresAt;

	// Hard end of the login session; rotation does not extend it
	@Column(nullable = false)
	private LocalDateTime familyExpiresAt;

	@Column(nullable = false)
	private boolean revoked;
}
