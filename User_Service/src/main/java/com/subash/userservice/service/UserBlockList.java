package com.subash.userservice.service;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.subash.userservice.exception.BlockListUnavailableException;

import lombok.RequiredArgsConstructor;

// Other services only check token signatures, so the gateway refuses users listed here
@Component
@RequiredArgsConstructor
public class UserBlockList {

	// Same key as the gateway's BlockedUserFilter
	static final String KEY_PREFIX = "blocked-user:";

	private final StringRedisTemplate redis;

	@Value("${jwt.expiration}")
	private long accessTokenMillis;

	public void block(Long userId) {
		try {
			redis.opsForValue().set(KEY_PREFIX + userId, "deleted", Duration.ofMillis(accessTokenMillis));
		} catch (DataAccessException e) {
			// The caller must not delete the user then
			throw new BlockListUnavailableException(e);
		}
	}
}
