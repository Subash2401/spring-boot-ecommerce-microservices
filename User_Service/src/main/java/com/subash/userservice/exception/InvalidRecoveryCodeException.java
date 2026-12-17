package com.subash.userservice.exception;

// One message for every reason, so it never reveals whether a username exists
public class InvalidRecoveryCodeException extends RuntimeException {

	public InvalidRecoveryCodeException() {
		super("Invalid username or recovery code");
	}
}
