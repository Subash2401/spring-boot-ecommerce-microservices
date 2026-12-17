package com.subash.userservice.exception;

public class AccountLockedException extends RuntimeException {

	public AccountLockedException() {
		super("Account locked, try again later");
	}
}
