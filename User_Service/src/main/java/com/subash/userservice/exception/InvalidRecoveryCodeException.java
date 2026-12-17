package com.subash.userservice.exception;

// Password reset failed -> 401. One message for every reason (unknown username, wrong code,
// reset locked, code just used by another reset), so the answer never reveals whether a
// username exists.
public class InvalidRecoveryCodeException extends RuntimeException {

	public InvalidRecoveryCodeException() {
		super("Invalid username or recovery code");
	}
}
