package com.subash.userservice.controller;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.subash.userservice.dto.AuthResult;
import com.subash.userservice.dto.LoginRequest;
import com.subash.userservice.dto.LoginResponse;
import com.subash.userservice.exception.InvalidRefreshTokenException;
import com.subash.userservice.dto.RecoveryCodeResponse;
import com.subash.userservice.dto.RegisterRequest;
import com.subash.userservice.dto.RegisterResponse;
import com.subash.userservice.dto.ResetPasswordRequest;
import com.subash.userservice.dto.UserResponse;
import com.subash.userservice.service.RecoveryCodeService;
import com.subash.userservice.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {
	
	private static final String REFRESH_COOKIE = "refresh_token";

	private final UserService userService;
	private final RecoveryCodeService recoveryCodeService;

	@PostMapping("/register")
	public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request){
		RegisterResponse response = userService.registerUser(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);			
	}

	@PostMapping("/reset-password")
	public ResponseEntity<RecoveryCodeResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request){
		return ResponseEntity.ok(new RecoveryCodeResponse(recoveryCodeService.resetPassword(request)));
	}
	
	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request){
		AuthResult result = userService.loginUser(request);
		return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, refreshCookie(result).toString()).body(result.body());
	}

	@PostMapping("/refresh")
	public ResponseEntity<LoginResponse> refresh(
			@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken){
		if (refreshToken == null || refreshToken.isBlank()) {
			throw new InvalidRefreshTokenException();
		}
		AuthResult result = userService.refresh(refreshToken);
		return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, refreshCookie(result).toString()).body(result.body());
	}

	// The access token stays valid until it expires; the client discards it
	@PostMapping("/logout")
	public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken){
		if (refreshToken != null && !refreshToken.isBlank()) {
			userService.logout(refreshToken);
		}
		ResponseCookie expired = cookieBuilder("").maxAge(0).build();
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, expired.toString()).build();
	}

	// SameSite=Strict against CSRF; not Secure because the site runs on plain HTTP
	private ResponseCookie refreshCookie(AuthResult result) {
		return cookieBuilder(result.refreshToken()).maxAge(result.refreshMaxAgeSeconds()).build();
	}

	private ResponseCookie.ResponseCookieBuilder cookieBuilder(String value) {
		return ResponseCookie.from(REFRESH_COOKIE, value).httpOnly(true).sameSite("Strict")
				.path("/users");
	}
	
	@GetMapping("/me")
	public ResponseEntity<UserResponse> getCurrentUser(Authentication authentication){
		String username = authentication.getName();
		UserResponse response = userService.getCurrentUser(username);
		return ResponseEntity.ok(response);
	}
	
	@PreAuthorize("hasRole('ADMIN')")
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteUser(@PathVariable Long id){
		userService.deleteUser(id);
		return ResponseEntity.noContent().build();
	}

	@PreAuthorize("hasRole('ADMIN')")
	@GetMapping("/names")
	public ResponseEntity<Map<Long, String>> getUsernames(@RequestParam List<Long> ids){
		return ResponseEntity.ok(userService.getUsernames(ids));
	}

	@PreAuthorize("hasRole('ADMIN')")
	@GetMapping("/all")
	public ResponseEntity<PagedModel<UserResponse>> getAllUsers(@PageableDefault(size = 20) Pageable pageable){
		return ResponseEntity.ok(new PagedModel<>(userService.getAllUsers(pageable)));
	}
	
}
