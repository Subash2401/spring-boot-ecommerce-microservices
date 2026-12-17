package com.subash.userservice.dto;

import java.util.Set;

import com.subash.userservice.entity.Role;

// Answer of POST /users/register: the new account plus its recovery code.
// This is the only time the code is sent; only its BCrypt hash is stored.
public record RegisterResponse(Long id, String name, String username, Set<Role> roles, String recoveryCode) {
}
