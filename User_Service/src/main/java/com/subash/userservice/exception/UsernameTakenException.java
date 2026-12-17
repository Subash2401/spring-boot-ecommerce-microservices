package com.subash.userservice.exception;

// Sign-up with a username that already exists -> 409. Only sign-up may say this;
// login and password reset never reveal whether a username exists.
public class UsernameTakenException extends RuntimeException {

	public UsernameTakenException() {
		super("Username is already taken");
	}
}
