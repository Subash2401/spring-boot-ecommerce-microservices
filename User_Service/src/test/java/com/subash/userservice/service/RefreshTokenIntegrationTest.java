package com.subash.userservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import com.subash.userservice.exception.InvalidRefreshTokenException;
import com.subash.userservice.service.RefreshTokenService.IssuedToken;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import(RefreshTokenService.class)
@Testcontainers
class RefreshTokenIntegrationTest {

	@Container
	@ServiceConnection
	static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

	@Autowired
	private RefreshTokenService refreshTokenService;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void flywayCreatesTheWholeSchema_onAnEmptyDatabase() {
		Integer v1 = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = 1", Integer.class);
		assertThat(v1).isEqualTo(1);
	}

	@Test
	void loginThenRefresh_works_andTheOldTokenCannotBeUsedAgain() {
		IssuedToken login = refreshTokenService.createForLogin(7L);

		IssuedToken refreshed = refreshTokenService.rotate(login.value());

		assertThat(refreshed.value()).isNotEqualTo(login.value());
		assertThatThrownBy(() -> refreshTokenService.rotate(login.value()))
				.isInstanceOf(InvalidRefreshTokenException.class);
	}

	@Test
	void reusingAnOldToken_alsoKillsTheNewestToken() {
		IssuedToken login = refreshTokenService.createForLogin(7L);
		IssuedToken newest = refreshTokenService.rotate(login.value());

		assertThatThrownBy(() -> refreshTokenService.rotate(login.value()))
				.isInstanceOf(InvalidRefreshTokenException.class);
		assertThatThrownBy(() -> refreshTokenService.rotate(newest.value()))
				.isInstanceOf(InvalidRefreshTokenException.class);
	}

	@Test
	void logout_revokesTheSession() {
		IssuedToken login = refreshTokenService.createForLogin(7L);

		refreshTokenService.revoke(login.value());

		assertThatThrownBy(() -> refreshTokenService.rotate(login.value()))
				.isInstanceOf(InvalidRefreshTokenException.class);
	}
}
