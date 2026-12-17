package Jar.ratelimit.algorithm;

import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.FixedWindowPolicy;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FixedWindowLimiterTest {

    private LettuceConnectionFactory factory;
    private StringRedisTemplate redis;
    private RateLimitPolicy policy;
    private FixedWindowLimiter limiter;
    private String client;
    private List<String> keys;

    @BeforeEach
    void setUp() {
        factory = new LettuceConnectionFactory("localhost", 6379);
        factory.afterPropertiesSet();
        factory.start();

        redis = new StringRedisTemplate(factory);
        policy = mock(RateLimitPolicy.class);
        limiter = new FixedWindowLimiter(policy, redis);

        client = "test-" + UUID.randomUUID();
        keys = new ArrayList<>();
    }

    private String key(long duration) {
        String key = "ratelimit:LOGIN:" + client + ":" + duration;

        if (!keys.contains(key)) {
            keys.add(key);
        }

        return key;
    }

    private void setPolicies(FixedWindowPolicy... policies) {
        when(policy.returnFixedWindowPolicy(RateLimitType.LOGIN))
            .thenReturn(List.of(policies));
    }

    private RateLimitResult request() {
        return limiter.checkRequest(client, RateLimitType.LOGIN);
    }

    @AfterEach
    void tearDown() {
        try {
            if (redis != null && keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } finally {
            if (factory != null) {
                factory.destroy();
            }
        }
    }

    // Test 1 — First request creates counters and TTLs
    @Test
    void shouldAllowFirstRequestAndCreateCounters() {
        setPolicies(
            new FixedWindowPolicy(2, 60),
            new FixedWindowPolicy(5, 3600)
        );

        String firstKey = key(60);
        String secondKey = key(3600);

        RateLimitResult result = request();

        assertTrue(result.allowed());
        assertEquals(0, result.retryAfterSeconds());

        assertEquals("1", redis.opsForValue().get(firstKey));
        assertEquals("1", redis.opsForValue().get(secondKey));

        assertTrue(redis.getExpire(firstKey) > 0);
        assertTrue(redis.getExpire(secondKey) > 0);
    }

    // Test 2 — Reject requests after reaching the limit
    @Test
    void shouldRejectWhenWindowLimitIsReached() {
        setPolicies(new FixedWindowPolicy(2, 60));

        String counter = key(60);

        assertTrue(request().allowed());
        assertTrue(request().allowed());

        RateLimitResult third = request();

        assertFalse(third.allowed());
        assertTrue(third.retryAfterSeconds() > 0);
        assertEquals("2", redis.opsForValue().get(counter));
    }

    // Test 3 — Rejection leaves other counters unchanged
    @Test
    void shouldNotIncrementOtherWindowsWhenOneIsExhausted() {
        setPolicies(
            new FixedWindowPolicy(2, 60),
            new FixedWindowPolicy(10, 3600)
        );

        String minute = key(60);
        String hour = key(3600);

        assertTrue(request().allowed());
        assertTrue(request().allowed());

        assertFalse(request().allowed());

        assertEquals("2", redis.opsForValue().get(minute));
        assertEquals("2", redis.opsForValue().get(hour));
    }

    // Test 4 — Requests are allowed after expiration
    @Test
    void shouldAllowRequestAfterWindowExpires()
            throws InterruptedException {

        setPolicies(new FixedWindowPolicy(1, 60));

        String counter = key(60);

        assertTrue(request().allowed());
        assertFalse(request().allowed());

        // Shorten the TTL for this test.
        assertTrue(redis.expire(counter, Duration.ofMillis(100)));

        long deadline = System.nanoTime()
            + TimeUnit.SECONDS.toNanos(5);

        while (Boolean.TRUE.equals(redis.hasKey(counter))
                && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }

        assertFalse(Boolean.TRUE.equals(redis.hasKey(counter)));

        assertTrue(request().allowed());
        assertEquals("1", redis.opsForValue().get(counter));
    }

    // Test 5 — Repair a counter without a TTL
    @Test
    void shouldRepairMissingTtl() {
        setPolicies(new FixedWindowPolicy(2, 60));

        String counter = key(60);

        // SET without expiration creates a persistent key.
        redis.opsForValue().set(counter, "2");

        assertEquals(-1L, redis.getExpire(counter));

        RateLimitResult result = request();

        assertFalse(result.allowed());
        assertEquals("2", redis.opsForValue().get(counter));
        assertTrue(redis.getExpire(counter) > 0);
        assertTrue(result.retryAfterSeconds() > 0);
    }

    // Test 6 — Concurrent requests cannot exceed the limit
    @Test
    void shouldRespectLimitForConcurrentRequests()
            throws Exception {

        setPolicies(new FixedWindowPolicy(5, 60));

        String counter = key(60);

        ExecutorService executor =
            Executors.newFixedThreadPool(10);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<RateLimitResult>> futures =
            new ArrayList<>();

        try {
            for (int i = 0; i < 20; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return request();
                }));
            }

            start.countDown();

            int allowed = 0;

            for (Future<RateLimitResult> future : futures) {
                if (future.get(10, TimeUnit.SECONDS).allowed()) {
                    allowed++;
                }
            }

            assertEquals(5, allowed);
            assertEquals("5", redis.opsForValue().get(counter));

        } finally {
            start.countDown();
            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    // Test 7 — Return the longest exhausted window TTL
    @Test
    void shouldReturnLongestRetryAfter() {
        setPolicies(
            new FixedWindowPolicy(2, 60),
            new FixedWindowPolicy(5, 3600)
        );

        String minute = key(60);
        String hour = key(3600);

        redis.opsForValue().set(
            minute, "2", Duration.ofSeconds(30)
        );

        redis.opsForValue().set(
            hour, "5", Duration.ofSeconds(600)
        );

        RateLimitResult result = request();

        assertFalse(result.allowed());

        // Allow for elapsed time during execution.
        assertTrue(result.retryAfterSeconds() >= 590);
        assertTrue(result.retryAfterSeconds() <= 600);

        assertEquals("2", redis.opsForValue().get(minute));
        assertEquals("5", redis.opsForValue().get(hour));
    }

    @Test
    void shouldNotModifyCountersWhenStoredCounterIsInvalid() {

        setPolicies(
            new FixedWindowPolicy(2, 60),
            new FixedWindowPolicy(5, 3600),
            new FixedWindowPolicy(20, 7200)
        );

        String first = key(60);
        String second = key(3600);
        String third = key(7200);

        redis.opsForValue().set(first, "1", Duration.ofSeconds(60));
        redis.opsForValue().set(second, "3", Duration.ofSeconds(3600));
        redis.opsForValue().set(third, "4.5", Duration.ofSeconds(7200));

        // Expect an exception because the third counter is invalid.
        assertThrows(RuntimeException.class, () -> request());

        // Verify that no counter was modified.
        assertAll(
            () -> assertEquals("1", redis.opsForValue().get(first)),
            () -> assertEquals("3", redis.opsForValue().get(second)),
            () -> assertEquals("4.5", redis.opsForValue().get(third))
        );
}
}