package com.subash.userservice.config;

import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.subash.userservice.dto.UsernameRules;
import com.subash.userservice.dto.WhitespaceChecks;
import com.subash.userservice.entity.Role;
import com.subash.userservice.entity.User;
import com.subash.userservice.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// Creates the first admin only while no admin exists; the admin gets no recovery code
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrap implements ApplicationRunner {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	@Value("${app.admin.username:}")
	private String adminUsername;

	@Value("${app.admin.password:}")
	private String adminPassword;

	@Override
	public void run(ApplicationArguments args) {
		// Fail fast: whitespace in .env is a mistake and is never trimmed
		if (hasWhitespace(adminUsername) || hasWhitespace(adminPassword)) {
			throw new IllegalStateException(
					"ADMIN_USERNAME and ADMIN_PASSWORD must not contain spaces; fix them in .env and restart");
		}
		if (userRepository.existsByRole(Role.ADMIN)) {
			return;
		}
		if (adminUsername.isBlank() || adminPassword.isBlank()) {
			log.warn("No admin user exists and ADMIN_USERNAME / ADMIN_PASSWORD are not set");
			return;
		}
		String username = UsernameRules.normalize(adminUsername);
		if (!UsernameRules.isValid(username)) {
			log.error("ADMIN_USERNAME is not valid ({}); admin not created", UsernameRules.MESSAGE);
			return;
		}
		if (adminPassword.length() < 8 || adminPassword.length() > 72) {
			log.error("ADMIN_PASSWORD must be 8 to 72 characters; admin not created");
			return;
		}
		if (userRepository.existsByUsername(username)) {
			log.error("ADMIN_USERNAME belongs to an existing user; roles of existing users are never changed, admin not created");
			return;
		}
		User admin = User.builder().name("Administrator").username(username)
				.password(passwordEncoder.encode(adminPassword)).roles(Set.of(Role.ADMIN)).build(); // admins do not shop
		User saved = userRepository.save(admin);
		log.info("Created the first admin user (id {})", saved.getId());
	}

	private static boolean hasWhitespace(String value) {
		return !value.matches(WhitespaceChecks.NO_WHITESPACE);
	}
}
