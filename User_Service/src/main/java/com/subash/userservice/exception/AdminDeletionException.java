package com.subash.userservice.exception;

// DELETE /users/{id} on an admin account -> 409. Admins are never deleted through the API,
// so an admin can delete neither itself nor another admin.
public class AdminDeletionException extends RuntimeException {

	public AdminDeletionException() {
		super("Admin accounts cannot be deleted");
	}
}
