package com.subash.userservice.exception;

public class AdminDeletionException extends RuntimeException {

	public AdminDeletionException() {
		super("Admin accounts cannot be deleted");
	}
}
