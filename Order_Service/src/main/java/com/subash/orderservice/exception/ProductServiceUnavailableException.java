package com.subash.orderservice.exception;

public class ProductServiceUnavailableException extends RuntimeException {

	public ProductServiceUnavailableException() {
		super("Product service unavailable, please try again");
	}
}
