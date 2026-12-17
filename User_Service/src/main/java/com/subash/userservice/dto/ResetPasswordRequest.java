package com.subash.userservice.dto;

import jakarta.validation.GroupSequence;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// No format check: a wrong username or code must get the same 401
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
