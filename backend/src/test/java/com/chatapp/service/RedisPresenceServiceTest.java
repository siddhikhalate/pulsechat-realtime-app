package com.chatapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class RedisPresenceServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;
    @Mock
    private SetOperations<String, String> setOps;

    private RedisPresenceService presenceService;

    @BeforeEach
    void setUp() {
        presenceService = new RedisPresenceService(redisTemplate, 60L);
    }

    @Test
    void markOnline_setsKeyWithTtlAndAddsToSet() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        presenceService.markOnline(5L);

        verify(valueOps).set("presence:user:5", "1", Duration.ofSeconds(60));
        verify(setOps).add(RedisPresenceService.ONLINE_SET_KEY, "5");
    }

    @Test
    void markOffline_deletesKeyAndRemovesFromSet() {
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        presenceService.markOffline(5L);

        verify(redisTemplate).delete("presence:user:5");
        verify(setOps).remove(RedisPresenceService.ONLINE_SET_KEY, "5");
    }

    @Test
    void getOnlineUserIds_filtersExpiredEntries() {
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(setOps.members(RedisPresenceService.ONLINE_SET_KEY)).thenReturn(Set.of("1", "2"));
        when(redisTemplate.hasKey("presence:user:1")).thenReturn(true);
        when(redisTemplate.hasKey("presence:user:2")).thenReturn(false);

        Set<Long> online = presenceService.getOnlineUserIds();

        assertThat(online).containsExactly(1L);
        verify(setOps).remove(RedisPresenceService.ONLINE_SET_KEY, "2");
    }
}
