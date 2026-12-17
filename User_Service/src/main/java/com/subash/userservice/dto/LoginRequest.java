package com.subash.userservice.dto;

import jakarta.validation.GroupSequence;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// No format check on the username here: a wrong username must get the same
// "Invalid username or password" as a wrong password. Only whitespace is refused: no account
// can have it in its username or password, so that error reveals nothing.
// Whitespace checks first, the other checks only when they pass (see WhitespaceChecks).
@GroupSequence({ WhitespaceChecks.class, LoginRequest.class })
@Getter
@Setter
@NoArgsConstructor
public class LoginRequest {

	@Pattern(regexp = WhitespaceChecks.NO_WHITESPACE, message = "Username can't contain spaces", groups = WhitespaceChecks.class)
	@NotBlank(message = "Username is required")
	private String username;

	@Pattern(regexp = WhitespaceChecks.NO_WHITESPACE, message = "Password can't contain spaces", groups = WhitespaceChecks.class)
	@NotBlank(message = "Password is required")
	private String password;
}
