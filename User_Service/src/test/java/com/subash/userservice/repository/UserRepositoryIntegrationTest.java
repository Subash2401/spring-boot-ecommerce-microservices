package com.subash.userservice.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import com.subash.userservice.entity.Role;
import com.subash.userservice.entity.User;

import jakarta.persistence.EntityManager;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Testcontainers
class UserRepositoryIntegrationTest {

	@Container
	@ServiceConnection
	static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

	@Autowired
	private UserRepository userRepository;
	@Autowired
	private EntityManager entityManager;

	@Test
	void savesAUser_andFindsItByUsername() {
		userRepository.saveAndFlush(user("alice", Role.USER));

		assertThat(userRepository.findByUsername("alice")).isPresent();
		assertThat(userRepository.existsByUsername("alice")).isTrue();
		assertThat(userRepository.existsByUsername("bob")).isFalse();
	}

	@Test
	void theDatabaseRefusesASecondUserWithTheSameUsername() {
		userRepository.saveAndFlush(user("alice", Role.USER));

		assertThatThrownBy(() -> userRepository.saveAndFlush(user("alice", Role.USER)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void existsByRole_findsTheAdmin() {
		assertThat(userRepository.existsByRole(Role.ADMIN)).isFalse();

		userRepository.saveAndFlush(user("admin", Role.ADMIN));

		assertThat(userRepository.existsByRole(Role.ADMIN)).isTrue();
	}

	@Test
	void resetPassword_worksOnlyOnceWithTheSameOldCode() {
		User user = user("alice", Role.USER);
		user.setRecoveryCodeHash("old-code-hash");
		user.setFailedLoginAttempts(3);
		Long id = userRepository.saveAndFlush(user).getId();

		int first = userRepository.resetPassword(id, "old-code-hash", "new-password-hash", "new-code-hash");
		int second = userRepository.resetPassword(id, "old-code-hash", "other-password-hash", "other-code-hash");

		assertThat(first).isEqualTo(1);
		assertThat(second).isZero();
		entityManager.clear(); // read the row from the database, not Hibernate's cache
		User saved = userRepository.findById(id).orElseThrow();
		assertThat(saved.getPassword()).isEqualTo("new-password-hash");
		assertThat(saved.getRecoveryCodeHash()).isEqualTo("new-code-hash");
		assertThat(saved.getFailedLoginAttempts()).isZero();
	}

	private static User user(String username, Role role) {
		return User.builder().name("Test").username(username).password("x".repeat(60)).roles(Set.of(role)).build();
	}
}
