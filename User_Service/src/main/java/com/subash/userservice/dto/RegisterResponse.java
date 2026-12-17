package com.subash.userservice.dto;

import java.util.Set;

import com.subash.userservice.entity.Role;

public record RegisterResponse(Long id, String name, String username, Set<Role> roles, String recoveryCode) {
}
