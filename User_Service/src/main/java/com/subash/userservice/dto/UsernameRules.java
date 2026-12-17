package com.subash.userservice.dto;

import java.util.Locale;

// Lower case, so "Bob" and "bob" are one account; never trimmed
public final class UsernameRules {

	public static final String PATTERN = "^[A-Za-z0-9._-]{3,20}$";
	public static final String MESSAGE = "Username must be 3 to 20 characters: letters, digits, '.', '_' or '-'";

	private UsernameRules() {
	}

	public static String normalize(String username) {
		return username == null ? null : username.toLowerCase(Locale.ROOT);
	}

	public static boolean isValid(String username) {
		return username != null && username.matches(PATTERN);
	}
}
