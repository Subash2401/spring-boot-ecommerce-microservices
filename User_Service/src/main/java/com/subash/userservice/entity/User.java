package com.subash.userservice.entity;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name="users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 100)
	private String name;

	@Column(nullable = false, unique = true, length = 20)
	private String username;

	@Column(nullable = false, length = 60)
	private String password;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name="user_id"))
	// VARCHAR, not a MySQL ENUM, so a new role needs no schema change
	@Column(name="role", length = 30)
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Builder.Default
	private Set<Role> roles=new HashSet<>();

	@Column(nullable = false)
	private int failedLoginAttempts;

	private LocalDateTime lockedUntil;

	// null = no code (the seeded admin)
	@Column(length = 60)
	private String recoveryCodeHash;

	@Column(nullable = false)
	private int failedRecoveryAttempts;

	private LocalDateTime recoveryLockedUntil;

	public boolean isLocked() {
		return lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now());
	}

	public boolean isRecoveryLocked() {
		return recoveryLockedUntil != null && recoveryLockedUntil.isAfter(LocalDateTime.now());
	}
}
