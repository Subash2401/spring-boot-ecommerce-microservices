package com.subash.userservice.dto;

public record AuthResult(LoginResponse body, String refreshToken, long refreshMaxAgeSeconds) {
}
