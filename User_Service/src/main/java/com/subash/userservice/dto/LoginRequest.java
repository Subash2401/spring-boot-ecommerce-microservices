package com.subash.userservice.dto;

import jakarta.validation.GroupSequence;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// No format check: a wrong username must get the same 401 as a wrong password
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
