package com.subash.userservice.dto;

// Answer of a successful password reset: the user's NEW recovery code (the old one is used up).
// It is shown once and never stored in plain text.
public record RecoveryCodeResponse(String recoveryCode) {
}
