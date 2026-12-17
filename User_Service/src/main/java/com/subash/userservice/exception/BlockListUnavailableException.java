package com.subash.userservice.exception;

// Redis (the block list of deleted users) could not be reached -> 503, and nothing is deleted.
public class BlockListUnavailableException extends RuntimeException {

	public BlockListUnavailableException(Throwable cause) {
		super("User deletion is not possible right now, please try again later", cause);
	}
}
