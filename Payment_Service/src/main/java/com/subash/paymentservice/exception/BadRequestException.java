package com.subash.paymentservice.exception;

// A request that is wrong in a way Bean Validation does not cover -> 400 with this message
// (for example more order ids than one page can hold).
public class BadRequestException extends RuntimeException {

	public BadRequestException(String message) {
		super(message);
	}
}
