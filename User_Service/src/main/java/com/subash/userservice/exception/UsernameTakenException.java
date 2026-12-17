package com.subash.userservice.exception;

// Only sign-up may reveal that a username exists
public class UsernameTakenException extends RuntimeException {

	public UsernameTakenException() {
		super("Username is already taken");
	}
}
