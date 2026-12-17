package com.subash.userservice.security;

import java.util.Collection;
import java.util.stream.Collectors;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.subash.userservice.entity.User;

public class CustomUserDetails implements UserDetails {

	private final User user;
	
	public CustomUserDetails(User user){
		this.user = user;
	}
	
	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		
		return user.getRoles().stream()
				.map(role -> new SimpleGrantedAuthority("ROLE_"+ role.name()))
				.collect(Collectors.toList());
	}

	@Override
	public String getPassword() {
		
		return user.getPassword();
	}

	// Spring Security's "username" is our username (also the token's "sub")
	@Override
	public String getUsername() {

		return user.getUsername();
	}

	public Long getId() {
		return user.getId();
	}
}
