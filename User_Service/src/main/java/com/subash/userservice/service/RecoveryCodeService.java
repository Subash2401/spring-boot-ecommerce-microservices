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

// Recovery codes: the only way back into an account when the password is forgotten (there is
// no email). Each user gets one code at sign-up. It is shown once; only its BCrypt hash is
// stored, like a password. A successful reset uses the code up and returns a NEW one.
//
// A code is 20 characters from a 32-letter alphabet without look-alikes (no I, O, 0, 1),
// shown in groups of four: "K7QM-2XPA-9HCD-WR4T-ZB3N". 32^20 = 2^100 possible codes.
// Wrong codes are limited twice: 5 per minute per IP at the gateway, and 5 in a row per
// account here (then password reset is blocked for 15 minutes).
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

	// A BCrypt hash of a code nobody has. Checking a code against it costs the same time as a
	// real check, so "unknown username" is not faster than "wrong code". Made on first use.
	private String dummyHash;

	// A new random code, formatted for reading: XXXX-XXXX-XXXX-XXXX-XXXX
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

	// What gets stored: the BCrypt hash of the code without dashes, in upper case
	public String hash(String code) {
		return passwordEncoder.encode(normalize(code));
	}

	// The user may type the code with or without dashes or spaces, in any case
	static String normalize(String typedCode) {
		return typedCode == null ? "" : typedCode.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
	}

	// Sets a new password when username and recovery code match, and returns the NEW code.
	// Every failure throws the same InvalidRecoveryCodeException (401). noRollbackFor keeps the
	// failed-attempt count that is saved just before that exception.
	@Transactional(noRollbackFor = InvalidRecoveryCodeException.class)
	public String resetPassword(ResetPasswordRequest request) {
		User user = userRepository.findByUsername(UsernameRules.normalize(request.getUsername())).orElse(null);
		String code = normalize(request.getRecoveryCode());

		// Unknown user, or a user without a code (the seeded admin): check against the dummy
		// hash anyway, so this answer takes as long as a wrong code
		if (user == null || user.getRecoveryCodeHash() == null) {
			passwordEncoder.matches(code, dummyHash());
			throw new InvalidRecoveryCodeException();
		}
		// Blocked after too many wrong codes: refused even with the right code (still checked, for the timing)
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
			// Another reset used this code a moment ago: it is no longer valid
			throw new InvalidRecoveryCodeException();
		}
		// A new password ends every login session (someone else may know the old password)
		refreshTokenService.revokeAllForUser(user.getId());
		log.info("Password reset with recovery code for user {}", user.getId());
		return newCode;
	}

	// After MAX_FAILED_RESETS wrong codes in a row, password reset is blocked for LOCK_MINUTES
	// The counter restarts at 0, so after the block ends the user gets MAX_FAILED_RESETS new tries.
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
