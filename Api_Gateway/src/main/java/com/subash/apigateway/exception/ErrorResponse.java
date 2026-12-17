package com.subash.apigateway.exception;

// The JSON body of every error: {"status": 404, "message": "..."}
public record ErrorResponse(int status, String message) {
}
