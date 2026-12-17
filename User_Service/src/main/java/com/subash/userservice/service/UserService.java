package com.subash.userservice.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.subash.userservice.dto.AuthResult;
import com.subash.userservice.dto.LoginRequest;
import com.subash.userservice.dto.LoginResponse;
import com.subash.userservice.dto.Paging;
import com.subash.userservice.dto.RegisterRequest;
import com.subash.userservice.dto.RegisterResponse;
import com.subash.userservice.dto.UserResponse;
import com.subash.userservice.dto.UsernameRules;
import com.subash.userservice.entity.Role;
import com.subash.userservice.entity.User;
import com.subash.userservice.exception.AccountLockedException;
import com.subash.userservice.exception.AdminDeletionException;
import com.subash.userservice.exception.BadRequestException;
import com.subash.userservice.exception.InvalidRefreshTokenException;
import com.subash.userservice.exception.UsernameTakenException;
import com.subash.userservice.repository.UserRepository;
import com.subash.userservice.security.CustomUserDetails;
import com.subash.userservice.security.JwtUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuthenticationManager authenticationManager;
	private final JwtUtil jwtUtil;
	private final RefreshTokenService refreshTokenService;
	private final RecoveryCodeService recoveryCodeService;
	private final UserBlockList userBlockList;

	private static final int MAX_FAILED_LOGINS = 5;
	private static final long LOCK_MINUTES = 15;

	// Creates the account and its recovery code. The code is returned this one time only;
	// the database keeps just its BCrypt hash.
	public RegisterResponse registerUser(RegisterRequest request) {
		String username = UsernameRules.normalize(request.getUsername());
		if (userRepository.existsByUsername(username)) {
			throw new UsernameTakenException();
		}

		User user = User.builder()
				.name(request.getName()) // stored as typed (validation already refused bad spaces)
				.username(username)
				.password(passwordEncoder.encode(request.getPassword()))
				.roles(Set.of(Role.USER))
				.build();
		String recoveryCode = recoveryCodeService.newCode();
		user.setRecoveryCodeHash(recoveryCodeService.hash(recoveryCode));
		try {
			// saveAndFlush: the INSERT runs now, so the unique index on username catches
			// two sign-ups with the same username at the same moment (the check above cannot)
			User saved = userRepository.saveAndFlush(user);
			return new RegisterResponse(saved.getId(), saved.getName(), saved.getUsername(), saved.getRoles(),
					recoveryCode);
		} catch (DataIntegrityViolationException e) {
			throw new UsernameTakenException();
		}
	}

	// Every failure gives the same BadCredentialsException ("Invalid username or password", 401):
	// unknown username, wrong password and locked account. So the answer never reveals whether
	// a username exists. Spring Security already checks a dummy password for unknown usernames,
	// so that case takes about as long as a wrong password.
	public AuthResult loginUser(LoginRequest request) {
		User user = userRepository.findByUsername(UsernameRules.normalize(request.getUsername())).orElse(null);

		// A locked account is refused without looking at the result of the password check.
		// The check still runs, so a locked account answers as slowly as any other.
		if (user != null && user.isLocked()) {
			passwordEncoder.matches(request.getPassword(), user.getPassword());
			throw new BadCredentialsException("Account locked");
		}

		Authentication authentication;
		try {
			authentication = authenticationManager.authenticate(
					new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
		} catch (BadCredentialsException e) {
			if (user != null) {
				recordFailedLogin(user);
			}
			throw e;
		}

		// Successful login clears the failed-attempt count and any expired lock
		if (user != null && (user.getFailedLoginAttempts() > 0 || user.getLockedUntil() != null)) {
			userRepository.updateLoginFailures(user.getId(), 0, null);
		}

		CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
		return tokensFor(userDetails, refreshTokenService.createForLogin(userDetails.getId()));
	}

	// New access token + new refresh token (the presented one is used up). The user is loaded
	// again, so changed roles or a lock take effect at the next refresh (within 30 minutes).
	// 423 here reveals nothing: only someone holding a valid refresh token gets this far.
	public AuthResult refresh(String refreshToken) {
		RefreshTokenService.IssuedToken next = refreshTokenService.rotate(refreshToken);
		User user = userRepository.findById(next.userId()).orElseThrow(InvalidRefreshTokenException::new);
		if (user.isLocked()) {
			throw new AccountLockedException();
		}
		return tokensFor(new CustomUserDetails(user), next);
	}

	public void logout(String refreshToken) {
		refreshTokenService.revoke(refreshToken);
	}

	private AuthResult tokensFor(CustomUserDetails userDetails, RefreshTokenService.IssuedToken refreshToken) {
		long refreshSeconds = Math.max(0, Duration.between(LocalDateTime.now(), refreshToken.expiresAt()).getSeconds());
		LoginResponse body = new LoginResponse(jwtUtil.generateToken(userDetails), "Bearer",
				jwtUtil.getExpirationSeconds());
		return new AuthResult(body, refreshToken.value(), refreshSeconds);
	}

	// After MAX_FAILED_LOGINS wrong passwords in a row the account is locked for LOCK_MINUTES.
	// The counter restarts at 0, so after the lock ends the user gets MAX_FAILED_LOGINS new tries.
	// Only the two counter columns are written (see UserRepository.updateLoginFailures).
	private void recordFailedLogin(User user) {
		int attempts = user.getFailedLoginAttempts() + 1;
		if (attempts >= MAX_FAILED_LOGINS) {
			userRepository.updateLoginFailures(user.getId(), 0, LocalDateTime.now().plusMinutes(LOCK_MINUTES));
			log.warn("Account {} locked for {} minutes after {} failed logins", user.getId(), LOCK_MINUTES, attempts);
		} else {
			userRepository.updateLoginFailures(user.getId(), attempts, user.getLockedUntil());
		}
	}

	private UserResponse mapToResponse(User user) {

		return UserResponse.builder()
				.id(user.getId())
				.name(user.getName())
				.username(user.getUsername())
				.roles(user.getRoles())
				.build();
	}

	public UserResponse getCurrentUser(String username) {
		User user = userRepository.findByUsername(UsernameRules.normalize(username))
				.orElseThrow(() -> new UsernameNotFoundException("User not found"));

		return mapToResponse(user);
	}

	// Oldest account first, by id (stable across pages)
	public Page<UserResponse> getAllUsers(Pageable pageable) {
		return userRepository.findAll(Paging.of(pageable, Sort.by("id"))).map(this::mapToResponse);
	}

	// Admin orders page: id -> username for up to one page of orders (at most 50 ids, the
	// largest page size). Unknown ids (deleted users) are simply not in the map.
	public Map<Long, String> getUsernames(List<Long> ids) {
		if (ids.size() > Paging.MAX_PAGE_SIZE) {
			throw new BadRequestException("At most " + Paging.MAX_PAGE_SIZE + " user ids");
		}
		Map<Long, String> names = new HashMap<>();
		for (User user : userRepository.findAllById(ids)) {
			names.put(user.getId(), user.getUsername());
		}
		return names;
	}

	// Admin: delete a user account. Their orders and payments stay as history (other services
	// keep only the user id; the admin orders page shows "deleted user").
	// 1. Put the user on the block list FIRST: if Redis is down this throws (503) and nothing is
	//    deleted, so a deleted user can never keep a working access token.
	// 2. Delete their refresh tokens: no new access token can be made.
	// 3. Delete the user (Hibernate deletes the user_roles rows first).
	// The user's current access token now gets 401 at the gateway and at User Service.
	@Transactional
	public void deleteUser(Long id) {
		User user = userRepository.findById(id).orElseThrow(() -> new UsernameNotFoundException("User not found"));
		if (user.getRoles().contains(Role.ADMIN)) {
			throw new AdminDeletionException(); // also covers "an admin deletes itself"
		}
		userBlockList.block(id);
		refreshTokenService.deleteAllForUser(id);
		userRepository.delete(user);
		log.info("Deleted user {}", id);
	}

}
