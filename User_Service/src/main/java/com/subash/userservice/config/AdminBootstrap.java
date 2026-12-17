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

// Creates the first admin at startup from ADMIN_USERNAME / ADMIN_PASSWORD (in .env), so a
// fresh install never needs a manual database edit. It only ever creates a NEW user, and only
// while no admin exists: it never changes roles on an existing user, and does nothing once an
// admin exists. Leave the variables empty to switch it off.
// The admin gets no recovery code (it would have to be printed in the log); the admin's
// password is in .env.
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
		// Whitespace in .env is a mistake (often a stray space at the end of the line), and the
		// value is never trimmed. Stop the service so the mistake is seen at once; the message
		// never contains the values themselves.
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
				.password(passwordEncoder.encode(adminPassword)).roles(Set.of(Role.ADMIN)).build(); // only ADMIN: an admin does not shop
		User saved = userRepository.save(admin);
		log.info("Created the first admin user (id {})", saved.getId());
	}

	// The same rule as sign-up (WhitespaceChecks.NO_WHITESPACE): any whitespace character
	private static boolean hasWhitespace(String value) {
		return !value.matches(WhitespaceChecks.NO_WHITESPACE);
	}
}
