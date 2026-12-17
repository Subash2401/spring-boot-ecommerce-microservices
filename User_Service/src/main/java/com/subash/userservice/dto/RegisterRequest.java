package com.subash.userservice.dto;

import jakarta.validation.GroupSequence;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Whitespace checks first, the other checks only when they pass (see WhitespaceChecks)
@GroupSequence({ WhitespaceChecks.class, RegisterRequest.class })
@Getter
@Setter
@NoArgsConstructor
public class RegisterRequest {

	@Pattern(regexp = WhitespaceChecks.NAME, message = WhitespaceChecks.NAME_MESSAGE, groups = WhitespaceChecks.class)
	@NotBlank(message = "Name is required")
	@Size(max = 100, message = "Name cannot be more than 100 characters")
	private String name;

	@Pattern(regexp = WhitespaceChecks.NO_WHITESPACE, message = "Username can't contain spaces", groups = WhitespaceChecks.class)
	@NotBlank(message = "Username is required")
	@Pattern(regexp = UsernameRules.PATTERN, message = UsernameRules.MESSAGE)
	private String username;

	// BCrypt only uses the first 72 bytes, and Spring Security rejects longer passwords
	@Pattern(regexp = WhitespaceChecks.NO_WHITESPACE, message = "Password can't contain spaces", groups = WhitespaceChecks.class)
	@NotBlank(message = "Password is required")
	@Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
	private String password;

	// The password typed a second time; checked here too, not only in the browser
	@Pattern(regexp = WhitespaceChecks.NO_WHITESPACE, message = "Repeated password can't contain spaces", groups = WhitespaceChecks.class)
	@NotBlank(message = "Please repeat the password")
	private String confirmPassword;

	// Bean Validation calls this "passwordConfirmed" check; false -> 400 with the message below
	@AssertTrue(message = "Passwords do not match")
	public boolean isPasswordConfirmed() {
		return password == null || password.equals(confirmPassword);
	}
}
