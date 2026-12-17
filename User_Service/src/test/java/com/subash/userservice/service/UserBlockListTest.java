package com.subash.userservice.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import com.subash.userservice.exception.BlockListUnavailableException;

// The block list entry for a deleted user. No Spring, no Redis: Mockito fakes the template.
@ExtendWith(MockitoExtension.class)
class UserBlockListTest {

	@Mock
	private StringRedisTemplate redis;
	@Mock
	private ValueOperations<String, String> values;

	@InjectMocks
	private UserBlockList userBlockList;

	@BeforeEach
	void setUp() {
		ReflectionTestUtils.setField(userBlockList, "accessTokenMillis", 1_800_000L); // 30 minutes
		when(redis.opsForValue()).thenReturn(values);
	}

	@Test
	void block_writesTheKey_thatExpiresWithTheLastPossibleAccessToken() {
		userBlockList.block(7L);

		verify(values).set("blocked-user:7", "deleted", Duration.ofMinutes(30));
	}

	@Test
	void block_redisDown_throws503Exception() {
		doThrow(new RedisConnectionFailureException("down")).when(values)
				.set("blocked-user:7", "deleted", Duration.ofMinutes(30));

		assertThatThrownBy(() -> userBlockList.block(7L)).isInstanceOf(BlockListUnavailableException.class);
	}
}
