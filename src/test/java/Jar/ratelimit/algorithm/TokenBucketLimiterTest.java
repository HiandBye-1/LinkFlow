package Jar.ratelimit.algorithm;

import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;
import Jar.ratelimit.policy.TokenBucketPolicy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TokenBucketLimiterTest {

    private LettuceConnectionFactory factory;
    private StringRedisTemplate redis;
    private RateLimitPolicy policy;
    private TokenBucketLimiter limiter;

    private String client;
    private String bucketKey;
    private List<String> keys;

    private static final RateLimitType TYPE = RateLimitType.ANALYTICS;

    // Creates a bucket with a specified number of tokens
    // and a simulated elapsed refill time.
    private static final DefaultRedisScript<Long> SEED_SCRIPT =
        new DefaultRedisScript<>("""
            local time = redis.call('TIME')

            local now = tonumber(time[1]) * 1000
                      + math.floor(tonumber(time[2]) / 1000)

            local lastRefill = now - tonumber(ARGV[2])

            redis.call('HSET', KEYS[1],
                'tokens', ARGV[1],
                'lastRefill', string.format('%.0f', lastRefill)
            )

            redis.call('EXPIRE', KEYS[1], 600)

            return lastRefill
            """, Long.class);


    @BeforeEach
    void setUp() {
        factory = new LettuceConnectionFactory("localhost", 6379);

        factory.afterPropertiesSet();
        factory.start();

        redis = new StringRedisTemplate(factory);
        policy = mock(RateLimitPolicy.class);
        limiter = new TokenBucketLimiter(policy, redis);

        keys = new ArrayList<>();

        client = "test-" + UUID.randomUUID();
        bucketKey = key(client);
    }


    private String key(String clientId) {
        String key = "ratelimit:bucket:" + TYPE + ":" + clientId;

        if (!keys.contains(key)) {
            keys.add(key);
        }

        return key;
    }


    private void setPolicy(int capacity, int refillRate,
                           long refillIntervalSeconds) {

        when(policy.returnTokenBucketPolicy(TYPE))
            .thenReturn(new TokenBucketPolicy(
                capacity,
                refillRate,
                refillIntervalSeconds
            ));
    }


    private RateLimitResult request() {
        return limiter.checkRequest(client, TYPE);
    }


    private int remainingTokens() {
        return Integer.parseInt(
            (String) redis.opsForHash().get(bucketKey, "tokens")
        );
    }


    private long lastRefill() {
        return Long.parseLong(
            (String) redis.opsForHash().get(bucketKey, "lastRefill")
        );
    }


    private long seedBucket(String tokens, long elapsedMs) {
        Long result = redis.execute(
            SEED_SCRIPT,
            List.of(bucketKey),
            tokens,
            String.valueOf(elapsedMs)
        );

        assertNotNull(result);

        return result;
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


    // Test 1 — Initialize bucket and consume one token
    @Test
    void shouldInitializeBucketAndConsumeToken() {

        setPolicy(5, 1, 60);

        assertFalse(Boolean.TRUE.equals(redis.hasKey(bucketKey)));

        RateLimitResult result = request();

        assertTrue(result.allowed());
        assertEquals(0L, result.retryAfterSeconds());

        assertEquals(4, remainingTokens());
        assertTrue(lastRefill() > 0);

        Long ttl = redis.getExpire(bucketKey, TimeUnit.MILLISECONDS);

        assertNotNull(ttl);
        assertTrue(ttl > 0);
        assertTrue(ttl <= 60_000);
    }


    // Test 2 — Reject request when all tokens are consumed
    @Test
    void shouldRejectWhenBucketIsEmpty() {

        setPolicy(3, 1, 60);

        assertTrue(request().allowed());
        assertTrue(request().allowed());
        assertTrue(request().allowed());

        assertEquals(0, remainingTokens());

        RateLimitResult result = request();

        assertFalse(result.allowed());
        assertTrue(result.retryAfterSeconds() > 0);
        assertEquals(0, remainingTokens());
    }


    // Test 3 — Refill tokens after a completed interval
    @Test
    void shouldRefillTokensAfterInterval() {

        setPolicy(5, 1, 60);

        // Empty bucket, last refill happened 70 seconds ago.
        long originalRefill = seedBucket("0", 70_000);

        RateLimitResult result = request();

        assertTrue(result.allowed());

        // One token refilled and immediately consumed.
        assertEquals(0, remainingTokens());

        assertEquals(
            originalRefill + 60_000,
            lastRefill()
        );
    }


    // Test 4 — Preserve partial refill progress
    @Test
    void shouldPreservePartialRefillProgress() {

        setPolicy(5, 1, 60);

        // 80 seconds elapsed:
        // 60 seconds = one completed interval
        // 20 seconds = partial progress
        long originalRefill = seedBucket("0", 80_000);

        RateLimitResult result = request();

        assertTrue(result.allowed());
        assertEquals(0, remainingTokens());

        // Advance by exactly one interval,
        // preserving the remaining 20 seconds.
        assertEquals(
            originalRefill + 60_000,
            lastRefill()
        );
    }


    // Test 5 — Refilled tokens cannot exceed capacity
    @Test
    void shouldNotExceedMaximumCapacity() {

        setPolicy(5, 2, 60);

        // Four tokens exist and three refill intervals elapsed.
        seedBucket("4", 180_000);

        RateLimitResult result = request();

        assertTrue(result.allowed());

        // min(5, 4 + 6) = 5
        // Consume one token = 4
        assertEquals(4, remainingTokens());
    }


    // Test 6 — Bucket expires when completely refilled
    @Test
    void shouldExpireWhenBucketWouldBecomeFull()
            throws InterruptedException {

        setPolicy(1, 1, 2);

        assertTrue(request().allowed());
        assertEquals(0, remainingTokens());

        Long ttl = redis.getExpire(
            bucketKey,
            TimeUnit.MILLISECONDS
        );

        assertNotNull(ttl);
        assertTrue(ttl > 0);
        assertTrue(ttl <= 2_000);

        long deadline = System.nanoTime()
            + TimeUnit.SECONDS.toNanos(8);

        while (Boolean.TRUE.equals(redis.hasKey(bucketKey))
                && System.nanoTime() < deadline) {

            Thread.sleep(20);
        }

        assertFalse(Boolean.TRUE.equals(redis.hasKey(bucketKey)));

        // A new full bucket should be initialized.
        assertTrue(request().allowed());
        assertEquals(0, remainingTokens());
    }


    // Test 7 — Concurrent requests cannot exceed capacity
    @Test
    void shouldRespectCapacityUnderConcurrentRequests()
            throws Exception {

        setPolicy(5, 1, 60);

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
            int rejected = 0;

            for (Future<RateLimitResult> future : futures) {

                RateLimitResult result =
                    future.get(10, TimeUnit.SECONDS);

                if (result.allowed()) {
                    allowed++;
                } else {
                    rejected++;
                }
            }

            assertEquals(5, allowed);
            assertEquals(15, rejected);
            assertEquals(0, remainingTokens());

        } finally {
            start.countDown();
            executor.shutdownNow();
            executor.awaitTermination(10, TimeUnit.SECONDS);
        }
    }


    // Test 8 — Invalid stored state must remain unchanged
    @Test
    void shouldNotModifyInvalidBucketState() {

        setPolicy(5, 1, 60);

        // Fractional tokens are invalid.
        seedBucket("4.5", 10_000);

        Map<Object, Object> originalState =
            redis.opsForHash().entries(bucketKey);

        assertThrows(RuntimeException.class, () -> request());

        Map<Object, Object> currentState =
            redis.opsForHash().entries(bucketKey);

        assertEquals(originalState, currentState);
    }


    // Test 9 — Calculate the correct retry duration
    @Test
    void shouldReturnCorrectRetryAfter() {

        setPolicy(5, 1, 60);

        // Empty bucket, 15 seconds into a 60-second interval.
        seedBucket("0", 15_000);

        RateLimitResult result = request();

        assertFalse(result.allowed());

        // Approximately 45 seconds remain.
        // Allow some tolerance for test execution time.
        assertTrue(result.retryAfterSeconds() >= 40);
        assertTrue(result.retryAfterSeconds() <= 45);

        assertEquals(0, remainingTokens());
    }


    // Test 10 — Separate clients have independent buckets
    @Test
    void shouldMaintainSeparateBucketsForDifferentClients() {

        setPolicy(1, 1, 60);

        String secondClient = "test-" + UUID.randomUUID();
        String secondClientKey = key(secondClient);

        // First client exhausts its bucket.
        assertTrue(request().allowed());
        assertFalse(request().allowed());

        // Second client still has its own available token.
        RateLimitResult secondResult =
            limiter.checkRequest(secondClient, TYPE);

        assertTrue(secondResult.allowed());

        assertEquals("0",
            redis.opsForHash().get(bucketKey, "tokens"));

        assertEquals("0",
            redis.opsForHash().get(secondClientKey, "tokens"));

        assertFalse(
            limiter.checkRequest(secondClient, TYPE).allowed()
        );
    }
}