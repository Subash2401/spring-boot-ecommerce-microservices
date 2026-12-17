package com.subash.userservice.exception;

public class BlockListUnavailableException extends RuntimeException {

	public BlockListUnavailableException(Throwable cause) {
		super("User deletion is not possible right now, please try again later", cause);
	}
}
