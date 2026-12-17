package com.subash.userservice.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.subash.userservice.dto.ResetPasswordRequest;
import com.subash.userservice.dto.UsernameRules;
import com.subash.userservice.entity.User;
import com.subash.userservice.exception.InvalidRecoveryCodeException;
import com.subash.userservice.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 20 characters from 32 without look-alikes = 2^100 codes; only the BCrypt hash is stored
@Service
@RequiredArgsConstructor
@Slf4j
public class RecoveryCodeService {

	private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
	private static final int CODE_LENGTH = 20;
	private static final int GROUP_SIZE = 4;
	private static final SecureRandom RANDOM = new SecureRandom();

	private static final int MAX_FAILED_RESETS = 5;
	private static final long LOCK_MINUTES = 15;

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final RefreshTokenService refreshTokenService;

	// Same cost as a real check, so an unknown username is not faster than a wrong code
	private String dummyHash;

	public String newCode() {
		StringBuilder code = new StringBuilder();
		for (int i = 0; i < CODE_LENGTH; i++) {
			if (i > 0 && i % GROUP_SIZE == 0) {
				code.append('-');
			}
			code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
		}
		return code.toString();
	}

	public String hash(String code) {
		return passwordEncoder.encode(normalize(code));
	}

	static String normalize(String typedCode) {
		return typedCode == null ? "" : typedCode.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
	}

	// noRollbackFor keeps the failed-attempt count saved just before the exception
	@Transactional(noRollbackFor = InvalidRecoveryCodeException.class)
	public String resetPassword(ResetPasswordRequest request) {
		User user = userRepository.findByUsername(UsernameRules.normalize(request.getUsername())).orElse(null);
		String code = normalize(request.getRecoveryCode());

		// No user or no code: check the dummy hash anyway, for equal timing
		if (user == null || user.getRecoveryCodeHash() == null) {
			passwordEncoder.matches(code, dummyHash());
			throw new InvalidRecoveryCodeException();
		}
		// Blocked: refused even with the right code (still checked, for the timing)
		if (user.isRecoveryLocked()) {
			passwordEncoder.matches(code, user.getRecoveryCodeHash());
			throw new InvalidRecoveryCodeException();
		}
		if (!passwordEncoder.matches(code, user.getRecoveryCodeHash())) {
			recordFailedReset(user);
			throw new InvalidRecoveryCodeException();
		}

		String newCode = newCode();
		int updated = userRepository.resetPassword(user.getId(), user.getRecoveryCodeHash(),
				passwordEncoder.encode(request.getNewPassword()), hash(newCode));
		if (updated == 0) {
			// Another reset used this code a moment ago
			throw new InvalidRecoveryCodeException();
		}
		// Someone else may know the old password
		refreshTokenService.revokeAllForUser(user.getId());
		log.info("Password reset with recovery code for user {}", user.getId());
		return newCode;
	}

	private void recordFailedReset(User user) {
		int attempts = user.getFailedRecoveryAttempts() + 1;
		if (attempts >= MAX_FAILED_RESETS) {
			userRepository.updateRecoveryFailures(user.getId(), 0, LocalDateTime.now().plusMinutes(LOCK_MINUTES));
			log.warn("Password reset for user {} blocked for {} minutes after {} wrong recovery codes", user.getId(),
					LOCK_MINUTES, attempts);
		} else {
			userRepository.updateRecoveryFailures(user.getId(), attempts, user.getRecoveryLockedUntil());
		}
	}

	private String dummyHash() {
		if (dummyHash == null) {
			dummyHash = passwordEncoder.encode("no-user-has-this-recovery-code");
		}
		return dummyHash;
	}
}
