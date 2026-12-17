package com.subash.userservice.dto;

import jakarta.validation.GroupSequence;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body of POST /users/reset-password ("forgot password").
// No format check on username or code: a wrong one must get the same
// "Invalid username or recovery code" as a missing user. Whitespace in the username is
// refused (no account can have it); the recovery code may contain spaces and dashes, they are
// ignored when it is checked (RecoveryCodeService.normalize).
// Whitespace checks first, the other checks only when they pass (see WhitespaceChecks).
@GroupSequence({ WhitespaceChecks.class, ResetPasswordRequest.class })
@Getter
@Setter
@NoArgsConstructor
public class ResetPasswordRequest {

	@Pattern(regexp = WhitespaceChecks.NO_WHITESPACE, message = "Username can't contain spaces", groups = WhitespaceChecks.class)
	@NotBlank(message = "Username is required")
	private String username;

	@NotBlank(message = "Recovery code is required")
	@Size(max = 64, message = "Recovery code is too long")
	private String recoveryCode;

	@Pattern(regexp = WhitespaceChecks.NO_WHITESPACE, message = "New password can't contain spaces", groups = WhitespaceChecks.class)
	@NotBlank(message = "New password is required")
	@Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
	private String newPassword;

	@Pattern(regexp = WhitespaceChecks.NO_WHITESPACE, message = "Repeated password can't contain spaces", groups = WhitespaceChecks.class)
	@NotBlank(message = "Please repeat the new password")
	private String confirmPassword;

	@AssertTrue(message = "Passwords do not match")
	public boolean isPasswordConfirmed() {
		return newPassword == null || newPassword.equals(confirmPassword);
	}
}
