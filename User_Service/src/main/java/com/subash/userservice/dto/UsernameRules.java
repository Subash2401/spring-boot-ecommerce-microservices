package com.subash.userservice.dto;

import java.util.Locale;

// The rules for a username, in one place.
// PATTERN: 3 to 20 characters, only letters, digits, dot, underscore and minus.
// normalize: usernames are stored and compared in lower case, so "Bob" and "bob" are the
// same account and nobody can register a look-alike of an existing name. It does NOT trim:
// a username with whitespace is rejected before it gets here (WhitespaceChecks).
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
