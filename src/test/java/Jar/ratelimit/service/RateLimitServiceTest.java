package Jar.ratelimit.service;

import Jar.ratelimit.algorithm.FixedWindowLimiter;
import Jar.ratelimit.algorithm.TokenBucketLimiter;
import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RateLimitServiceTest {

    private RateLimitPolicy policy;
    private FixedWindowLimiter windowLimiter;
    private TokenBucketLimiter tokenBucketLimiter;
    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        policy = mock(RateLimitPolicy.class);
        windowLimiter = mock(FixedWindowLimiter.class);
        tokenBucketLimiter = mock(TokenBucketLimiter.class);

        rateLimitService = new RateLimitService(
            policy, windowLimiter, tokenBucketLimiter
        );
    }

    // Test 1 — Fixed-window algorithm selection
    @Test
    void shouldUseFixedWindowLimiter() {

        String key = "192.168.1.10";
        RateLimitType type = RateLimitType.LOGIN;

        RateLimitResult expected = new RateLimitResult(true, 0);

        when(policy.isFixedWindow(type)).thenReturn(true);

        when(windowLimiter.checkRequest(key, type))
            .thenReturn(expected);

        RateLimitResult result =
            rateLimitService.checkRequest(key, type);

        assertSame(expected, result);

        verify(windowLimiter).checkRequest(key, type);
        verifyNoInteractions(tokenBucketLimiter);
    }

    // Test 2 — Token-bucket algorithm selection
    @Test
    void shouldUseTokenBucketLimiter() {

        String key = "123";
        RateLimitType type = RateLimitType.ANALYTICS;

        RateLimitResult expected = new RateLimitResult(false, 5);

        when(policy.isFixedWindow(type)).thenReturn(false);
        when(policy.isTokenBucket(type)).thenReturn(true);

        when(tokenBucketLimiter.checkRequest(key, type))
            .thenReturn(expected);

        RateLimitResult result =
            rateLimitService.checkRequest(key, type);

        assertSame(expected, result);

        verify(tokenBucketLimiter).checkRequest(key, type);
        verifyNoInteractions(windowLimiter);
    }

    // Test 3 — Missing policy configuration
    @Test
    void shouldRejectUnconfiguredPolicy() {

        RateLimitType type = RateLimitType.LOGIN;

        when(policy.isFixedWindow(type)).thenReturn(false);
        when(policy.isTokenBucket(type)).thenReturn(false);

        assertThrows(
            IllegalStateException.class,
            () -> rateLimitService.checkRequest("123", type)
        );

        verifyNoInteractions(windowLimiter, tokenBucketLimiter);
    }

    // Test 4 — Null client identifier
    @Test
    void shouldRejectNullKey() {

        assertThrows(
            IllegalArgumentException.class,
            () -> rateLimitService.checkRequest(
                null, RateLimitType.LOGIN
            )
        );

        verifyNoInteractions(
            policy, windowLimiter, tokenBucketLimiter
        );
    }

    // Test 5 — Empty or whitespace-only client identifier
    @Test
    void shouldRejectBlankKey() {

        assertThrows(
            IllegalArgumentException.class,
            () -> rateLimitService.checkRequest(
                "", RateLimitType.LOGIN
            )
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> rateLimitService.checkRequest(
                "   ", RateLimitType.LOGIN
            )
        );

        verifyNoInteractions(
            policy, windowLimiter, tokenBucketLimiter
        );
    }
}