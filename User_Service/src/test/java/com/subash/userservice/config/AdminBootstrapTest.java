package com.subash.userservice.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.subash.userservice.entity.Role;
import com.subash.userservice.entity.User;
import com.subash.userservice.repository.UserRepository;

// Admin seeding from ADMIN_USERNAME / ADMIN_PASSWORD. No Spring: the two @Value fields are
// set directly with ReflectionTestUtils.
@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

	@Mock
	private UserRepository userRepository;
	@Mock
	private PasswordEncoder passwordEncoder;

	@InjectMocks
	private AdminBootstrap adminBootstrap;

	@Test
	void usernameWithATrailingSpace_stopsTheStartup() {
		settings("admin ", "adminpass123");

		assertThatThrownBy(() -> adminBootstrap.run(null))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("ADMIN_USERNAME and ADMIN_PASSWORD must not contain spaces; fix them in .env and restart");
		verifyNoInteractions(userRepository); // nothing is looked up or saved
	}

	@Test
	void passwordWithASpace_stopsTheStartup_withoutShowingThePassword() {
		settings("admin", "admin pass123");

		assertThatThrownBy(() -> adminBootstrap.run(null))
				.isInstanceOf(IllegalStateException.class)
				.message().doesNotContain("admin pass123");
		verifyNoInteractions(userRepository);
	}

	@Test
	void validSettings_createTheAdmin_withTheUsernameInLowerCase() {
		settings("Admin", "adminpass123");
		when(userRepository.existsByRole(Role.ADMIN)).thenReturn(false);
		when(userRepository.existsByUsername("admin")).thenReturn(false);
		when(passwordEncoder.encode("adminpass123")).thenReturn("bcrypt-hash");
		when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

		adminBootstrap.run(null);

		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(userRepository).save(saved.capture());
		assertThat(saved.getValue().getUsername()).isEqualTo("admin");
		assertThat(saved.getValue().getRoles()).containsExactly(Role.ADMIN); // no USER role: admins do not shop
	}

	@Test
	void anAdminExists_nothingIsCreated() {
		settings("admin", "adminpass123");
		when(userRepository.existsByRole(Role.ADMIN)).thenReturn(true);

		adminBootstrap.run(null);

		verify(userRepository, never()).save(any(User.class));
	}

	private void settings(String username, String password) {
		ReflectionTestUtils.setField(adminBootstrap, "adminUsername", username);
		ReflectionTestUtils.setField(adminBootstrap, "adminPassword", password);
	}
}
