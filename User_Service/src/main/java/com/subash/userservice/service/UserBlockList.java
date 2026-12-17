package com.subash.userservice.service;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.subash.userservice.exception.BlockListUnavailableException;

import lombok.RequiredArgsConstructor;

// The block list of deleted users, in the Redis that the API gateway also uses.
//
// Why: an access token stays valid until it expires (at most 30 minutes), and Order, Payment,
// Product and Notification only check its signature. So when a user is deleted, their id is
// written here, and the gateway answers 401 to every token with that userId
// (Api_Gateway security/BlockedUserFilter). The entry expires together with the last token
// that could still exist, so the list never grows.
@Component
@RequiredArgsConstructor
public class UserBlockList {

	// The same key as in the gateway's BlockedUserFilter: "blocked-user:<userId>"
	static final String KEY_PREFIX = "blocked-user:";

	private final StringRedisTemplate redis;

	// Access-token lifetime in milliseconds (the same property JwtUtil uses)
	@Value("${jwt.expiration}")
	private long accessTokenMillis;

	public void block(Long userId) {
		try {
			redis.opsForValue().set(KEY_PREFIX + userId, "deleted", Duration.ofMillis(accessTokenMillis));
		} catch (DataAccessException e) {
			// Redis down: the caller must not delete the user (their token would keep working)
			throw new BlockListUnavailableException(e);
		}
	}
}
