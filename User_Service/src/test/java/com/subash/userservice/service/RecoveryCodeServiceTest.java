package com.subash.userservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.subash.userservice.dto.ResetPasswordRequest;
import com.subash.userservice.entity.User;
import com.subash.userservice.exception.InvalidRecoveryCodeException;
import com.subash.userservice.repository.UserRepository;

// Unit tests for recovery codes and password reset. No Spring, no database: Mockito fakes the
// repository, the password encoder and the refresh tokens.
@ExtendWith(MockitoExtension.class)
class RecoveryCodeServiceTest {

	private static final String CODE = "K7QM-2XPA-9HCD-WR4T-ZB3N";
	private static final String CODE_WITHOUT_DASHES = "K7QM2XPA9HCDWR4TZB3N";
	private static final String CODE_PATTERN = "[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){4}";

	@Mock
	private UserRepository userRepository;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private RefreshTokenService refreshTokenService;

	@InjectMocks
	private RecoveryCodeService recoveryCodeService;

	@Test
	void newCode_has20CharactersInGroupsOfFour_withoutLookAlikes_andIsRandom() {
		String first = recoveryCodeService.newCode();
		String second = recoveryCodeService.newCode();

		assertThat(first).matches(CODE_PATTERN); // no I, O, 0 or 1
		assertThat(first).isNotEqualTo(second);
	}

	@Test
	void rightCode_setsTheNewPassword_returnsANewCode_andEndsAllSessions() {
		User user = user();
		when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
		when(passwordEncoder.matches(CODE_WITHOUT_DASHES, "old-code-hash")).thenReturn(true);
		when(passwordEncoder.encode(anyString())).thenAnswer(call -> "hash-of-" + call.getArgument(0));
		when(userRepository.resetPassword(eq(1L), eq("old-code-hash"), anyString(), anyString())).thenReturn(1);

		String newCode = recoveryCodeService.resetPassword(request("Alice", CODE));

		assertThat(newCode).matches(CODE_PATTERN).isNotEqualTo(CODE);
		verify(userRepository).resetPassword(1L, "old-code-hash", "hash-of-newpass123",
				"hash-of-" + newCode.replace("-", ""));
		verify(refreshTokenService).revokeAllForUser(1L);
	}

	@Test
	void theCodeMayBeTypedInLowerCase_withSpacesInsteadOfDashes() {
		when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user()));
		when(passwordEncoder.matches(CODE_WITHOUT_DASHES, "old-code-hash")).thenReturn(true);
		when(passwordEncoder.encode(anyString())).thenReturn("some-hash");
		when(userRepository.resetPassword(anyLong(), anyString(), anyString(), anyString())).thenReturn(1);

		recoveryCodeService.resetPassword(request("alice", "k7qm 2xpa 9hcd wr4t zb3n"));

		verify(passwordEncoder).matches(CODE_WITHOUT_DASHES, "old-code-hash");
	}

	@Test
	void wrongCode_isRefused_andCounted() {
		when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user()));
		when(passwordEncoder.matches(anyString(), eq("old-code-hash"))).thenReturn(false);

		assertThatThrownBy(() -> recoveryCodeService.resetPassword(request("alice", "AAAA-AAAA-AAAA-AAAA-AAAA")))
				.isInstanceOf(InvalidRecoveryCodeException.class);
		verify(userRepository).updateRecoveryFailures(1L, 1, null);
		verify(userRepository, never()).resetPassword(anyLong(), anyString(), anyString(), anyString());
	}

	@Test
	void fifthWrongCode_blocksPasswordResetFor15Minutes() {
		User user = user();
		user.setFailedRecoveryAttempts(4);
		when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
		when(passwordEncoder.matches(anyString(), eq("old-code-hash"))).thenReturn(false);

		assertThatThrownBy(() -> recoveryCodeService.resetPassword(request("alice", "AAAA-AAAA-AAAA-AAAA-AAAA")))
				.isInstanceOf(InvalidRecoveryCodeException.class);
		verify(userRepository).updateRecoveryFailures(eq(1L), eq(0), any(LocalDateTime.class));
	}

	@Test
	void blockedAccount_isRefusedEvenWithTheRightCode_afterTheSameCheck() {
		User user = user();
		user.setRecoveryLockedUntil(LocalDateTime.now().plusMinutes(10));
		when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> recoveryCodeService.resetPassword(request("alice", CODE)))
				.isInstanceOf(InvalidRecoveryCodeException.class);
		verify(passwordEncoder).matches(CODE_WITHOUT_DASHES, "old-code-hash"); // same work, same timing
		verify(userRepository, never()).resetPassword(anyLong(), anyString(), anyString(), anyString());
	}

	@Test
	void unknownUsername_getsTheSameError_afterADummyCheck_andChangesNothing() {
		when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());
		when(passwordEncoder.encode(anyString())).thenReturn("dummy-hash");

		assertThatThrownBy(() -> recoveryCodeService.resetPassword(request("nobody", CODE)))
				.isInstanceOf(InvalidRecoveryCodeException.class);
		verify(passwordEncoder).matches(CODE_WITHOUT_DASHES, "dummy-hash"); // costs the same as a real check
		verify(userRepository, never()).updateRecoveryFailures(anyLong(), anyInt(), any());
	}

	@Test
	void codeAlreadyUsedByAnotherResetAtTheSameMoment_isRefused() { // one-time use
		when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user()));
		when(passwordEncoder.matches(CODE_WITHOUT_DASHES, "old-code-hash")).thenReturn(true);
		when(passwordEncoder.encode(anyString())).thenReturn("some-hash");
		when(userRepository.resetPassword(anyLong(), anyString(), anyString(), anyString())).thenReturn(0);

		assertThatThrownBy(() -> recoveryCodeService.resetPassword(request("alice", CODE)))
				.isInstanceOf(InvalidRecoveryCodeException.class);
		verify(refreshTokenService, never()).revokeAllForUser(anyLong());
	}

	private static User user() {
		return User.builder().id(1L).name("Alice").username("alice").password("password-hash")
				.recoveryCodeHash("old-code-hash").build();
	}

	private static ResetPasswordRequest request(String username, String code) {
		ResetPasswordRequest request = new ResetPasswordRequest();
		request.setUsername(username);
		request.setRecoveryCode(code);
		request.setNewPassword("newpass123");
		request.setConfirmPassword("newpass123");
		return request;
	}
}
