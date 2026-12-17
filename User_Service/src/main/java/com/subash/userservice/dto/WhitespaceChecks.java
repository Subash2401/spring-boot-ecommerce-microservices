package com.subash.userservice.dto;

// Validation group listed first in @GroupSequence, so whitespace errors come alone; (?U) = Unicode
public interface WhitespaceChecks {

	String NO_WHITESPACE = "(?U)^\\S*$";

	String NAME = "(?U)^(\\S+( \\S+)*)?$";
	String NAME_MESSAGE = "Name can only have single spaces between words, none at the start or end";
}
