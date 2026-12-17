package com.subash.userservice.dto;

// Whitespace rules for sign-up, login and password reset. Values are never trimmed or changed:
// a value that breaks a rule is rejected with a clear message.
//
// This interface is also a validation GROUP. Each request class lists it first in its
// @GroupSequence, so these checks run before the normal ones (required, length, format), and
// the normal ones run only when these pass. So "bob smith" gets just "Username can't contain
// spaces", not also the username format message.
//
// "(?U)" makes \s and \S Unicode-aware, so tabs, line breaks and non-breaking spaces count as
// whitespace too, the same as \s in the browser's JavaScript.
public interface WhitespaceChecks {

	// No whitespace anywhere. An empty value passes here; @NotBlank reports it afterwards.
	String NO_WHITESPACE = "(?U)^\\S*$";

	// Words separated by single spaces: "John Smith" yes; " John", "John ", "John  Smith" and
	// a tab between words no. Empty passes here; @NotBlank reports it afterwards.
	String NAME = "(?U)^(\\S+( \\S+)*)?$";
	String NAME_MESSAGE = "Name can only have single spaces between words, none at the start or end";
}
