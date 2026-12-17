package com.subash.userservice.exception;

public class InvalidRefreshTokenException extends RuntimeException {

	public InvalidRefreshTokenException() {
		super("Refresh token is invalid or expired, please log in again");
	}
}
