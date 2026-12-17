package com.subash.userservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.subash.userservice.dto.LoginRequest;
import com.subash.userservice.dto.RegisterRequest;
import com.subash.userservice.dto.RegisterResponse;
import com.subash.userservice.entity.Role;
import com.subash.userservice.entity.User;
import com.subash.userservice.exception.AdminDeletionException;
import com.subash.userservice.exception.BadRequestException;
import com.subash.userservice.exception.BlockListUnavailableException;
import com.subash.userservice.exception.UsernameTakenException;
import com.subash.userservice.repository.UserRepository;
import com.subash.userservice.security.JwtUtil;

// Unit tests for sign-up and login. No Spring, no database: Mockito fakes the dependencies.
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

	@Mock
	private UserRepository userRepository;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private AuthenticationManager authenticationManager;
	@Mock
	private JwtUtil jwtUtil;
	@Mock
	private RefreshTokenService refreshTokenService;
	@Mock
	private RecoveryCodeService recoveryCodeService;
	@Mock
	private UserBlockList userBlockList;

	@InjectMocks
	private UserService userService;

	// ---- sign-up -------------------------------------------------------------------------

	@Test
	void register_storesTheUsernameInLowerCase_andOnlyHashes_andReturnsTheRecoveryCodeOnce() {
		when(userRepository.existsByUsername("alice")).thenReturn(false);
		when(passwordEncoder.encode("secret123")).thenReturn("bcrypt-hash");
		when(recoveryCodeService.newCode()).thenReturn("AAAA-BBBB-CCCC-DDDD-EEEE");
		when(recoveryCodeService.hash("AAAA-BBBB-CCCC-DDDD-EEEE")).thenReturn("code-hash");
		when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> {
			User user = call.getArgument(0);
			user.setId(1L);
			return user;
		});

		RegisterResponse response = userService.registerUser(register("Alice"));

		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(userRepository).saveAndFlush(saved.capture());
		assertThat(saved.getValue().getUsername()).isEqualTo("alice");
		assertThat(saved.getValue().getPassword()).isEqualTo("bcrypt-hash");
		assertThat(saved.getValue().getRecoveryCodeHash()).isEqualTo("code-hash");
		assertThat(saved.getValue().getRoles()).containsExactly(Role.USER);
		assertThat(response.username()).isEqualTo("alice");
		assertThat(response.recoveryCode()).isEqualTo("AAAA-BBBB-CCCC-DDDD-EEEE");
	}

	@Test
	void register_takenUsername_isRefused() { // 409 "Username is already taken"
		when(userRepository.existsByUsername("alice")).thenReturn(true);

		assertThatThrownBy(() -> userService.registerUser(register("ALICE"))).isInstanceOf(UsernameTakenException.class);
		verify(userRepository, never()).saveAndFlush(any());
	}

	@Test
	void register_sameUsernameAtTheSameMoment_isRefusedByTheUniqueIndex() {
		when(userRepository.existsByUsername("alice")).thenReturn(false);
		when(passwordEncoder.encode("secret123")).thenReturn("bcrypt-hash");
		when(recoveryCodeService.newCode()).thenReturn("AAAA-BBBB-CCCC-DDDD-EEEE");
		when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

		assertThatThrownBy(() -> userService.registerUser(register("alice"))).isInstanceOf(UsernameTakenException.class);
	}

	// ---- login: every failure looks the same ---------------------------------------------

	@Test
	void login_lockedAccount_givesTheSameErrorAsAWrongPassword() {
		User user = user();
		user.setLockedUntil(LocalDateTime.now().plusMinutes(10));
		when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> userService.loginUser(login("alice", "secret123")))
				.isInstanceOf(BadCredentialsException.class);
		// The password is still checked, so a locked account answers as slowly as any other
		verify(passwordEncoder).matches("secret123", "bcrypt-hash");
		verify(authenticationManager, never()).authenticate(any());
	}

	@Test
	void login_wrongPassword_countsTheFailedAttempt() {
		User user = user();
		when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
		when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

		assertThatThrownBy(() -> userService.loginUser(login("Alice", "wrong-password")))
				.isInstanceOf(BadCredentialsException.class);
		// Only the counter is written, never the whole user
		verify(userRepository).updateLoginFailures(1L, 1, null);
		verify(userRepository, never()).save(any());
	}

	@Test
	void login_unknownUsername_givesTheSameError_andSavesNothing() {
		when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());
		when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

		assertThatThrownBy(() -> userService.loginUser(login("nobody", "whatever1")))
				.isInstanceOf(BadCredentialsException.class);
		verify(userRepository, never()).save(any());
		verify(userRepository, never()).updateLoginFailures(any(), anyInt(), any());
	}

	// ---- delete (admin) -------------------------------------------------------------------

	@Test
	void deleteUser_blocksFirst_thenDeletesRefreshTokens_thenTheUser() {
		User alice = user();
		when(userRepository.findById(1L)).thenReturn(Optional.of(alice));

		userService.deleteUser(1L);

		// The order matters: blocked before anything is deleted
		InOrder order = inOrder(userBlockList, refreshTokenService, userRepository);
		order.verify(userBlockList).block(1L);
		order.verify(refreshTokenService).deleteAllForUser(1L);
		order.verify(userRepository).delete(alice);
	}

	@Test
	void deleteUser_admin_isRefused_andNothingHappens() { // 409, also when an admin tries itself
		User admin = User.builder().id(2L).name("Administrator").username("admin").password("bcrypt-hash")
				.roles(Set.of(Role.ADMIN)).build();
		when(userRepository.findById(2L)).thenReturn(Optional.of(admin));

		assertThatThrownBy(() -> userService.deleteUser(2L)).isInstanceOf(AdminDeletionException.class);
		verifyNoInteractions(userBlockList, refreshTokenService);
		verify(userRepository, never()).delete(any(User.class));
	}

	@Test
	void deleteUser_unknownId_gives404() {
		when(userRepository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> userService.deleteUser(99L)).isInstanceOf(UsernameNotFoundException.class);
		verifyNoInteractions(userBlockList, refreshTokenService);
	}

	@Test
	void deleteUser_blockListDown_deletesNothing() { // 503: a deleted user must never keep a working token
		when(userRepository.findById(1L)).thenReturn(Optional.of(user()));
		doThrow(new BlockListUnavailableException(new RuntimeException("Redis down"))).when(userBlockList).block(1L);

		assertThatThrownBy(() -> userService.deleteUser(1L)).isInstanceOf(BlockListUnavailableException.class);
		verifyNoInteractions(refreshTokenService);
		verify(userRepository, never()).delete(any(User.class));
	}

	private static RegisterRequest register(String username) {
		RegisterRequest request = new RegisterRequest();
		request.setName("Alice");
		request.setUsername(username);
		request.setPassword("secret123");
		request.setConfirmPassword("secret123");
		return request;
	}

	private static LoginRequest login(String username, String password) {
		LoginRequest request = new LoginRequest();
		request.setUsername(username);
		request.setPassword(password);
		return request;
	}

	// ---- admin orders page: id -> username ---------------------------------------------------

	@Test
	void getUsernames_givesKnownUsers_andLeavesOutDeletedOnes() {
		// user 1 exists, user 99 was deleted: findAllById simply does not return it
		when(userRepository.findAllById(List.of(1L, 99L))).thenReturn(List.of(user()));

		Map<Long, String> names = userService.getUsernames(List.of(1L, 99L));

		assertThat(names).containsExactly(Map.entry(1L, "alice"));
	}

	@Test
	void getUsernames_moreThan50Ids_isRefused() { // 400
		List<Long> ids = LongStream.rangeClosed(1, 51).boxed().toList();

		assertThatThrownBy(() -> userService.getUsernames(ids)).isInstanceOf(BadRequestException.class);
		verify(userRepository, never()).findAllById(any());
	}

	private static User user() {
		return User.builder().id(1L).name("Alice").username("alice").password("bcrypt-hash")
				.roles(Set.of(Role.USER)).build();
	}
}
