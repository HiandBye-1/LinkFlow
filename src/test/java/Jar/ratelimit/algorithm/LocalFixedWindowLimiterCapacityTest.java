package Jar.ratelimit.algorithm;

import Jar.exception.LocalRateLimitCapacityException;
import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class LocalFixedWindowLimiterCapacityTest {

    private RateLimitPolicy policy;
    private AtomicLong clock;

    @BeforeEach
    void setUp() {
        policy = new RateLimitPolicy();
        clock = new AtomicLong(0);
    }

    // Test 1: Zero capacity is invalid
    @Test
    void shouldRejectZeroCapacity() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new LocalFixedWindowLimiter(
                policy, clock::get, 0
            )
        );
    }

    // Test 2: Negative capacity is invalid
    @Test
    void shouldRejectNegativeCapacity() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new LocalFixedWindowLimiter(
                policy, clock::get, -5
            )
        );
    }

    // Test 3: New identities cannot exceed maximum capacity
    @Test
    void shouldRejectNewIdentityWhenCapacityIsFull() {

        LocalFixedWindowLimiter limiter =
            new LocalFixedWindowLimiter(policy, clock::get, 2);

        assertTrue(
            limiter.checkRequest("user1", RateLimitType.LOGIN).allowed()
        );

        assertTrue(
            limiter.checkRequest("user2", RateLimitType.LOGIN).allowed()
        );

        assertThrows(
            LocalRateLimitCapacityException.class,
            () -> limiter.checkRequest("user3", RateLimitType.LOGIN)
        );

        assertEquals(2, limiter.storedIdentityCount());
    }

    // Test 4: Existing identities do not consume additional permits
    @Test
    void shouldAllowExistingIdentityWhenCapacityIsFull() {

        LocalFixedWindowLimiter limiter =
            new LocalFixedWindowLimiter(policy, clock::get, 1);

        RateLimitResult first =
            limiter.checkRequest("user1", RateLimitType.LOGIN);

        RateLimitResult second =
            limiter.checkRequest("user1", RateLimitType.LOGIN);

        RateLimitResult third =
            limiter.checkRequest("user1", RateLimitType.LOGIN);

        assertTrue(first.allowed());
        assertTrue(second.allowed());

        // Rejected by the normal 2 requests/second policy
        assertFalse(third.allowed());
        assertEquals(1L, third.retryAfterSeconds());

        // Still only one stored identity
        assertEquals(1, limiter.storedIdentityCount());

        assertThrows(
            LocalRateLimitCapacityException.class,
            () -> limiter.checkRequest("user2", RateLimitType.LOGIN)
        );
    }

    // Test 5: Partially expired windows must not release permits
    @Test
    void shouldNotReleasePermitWhenSomeWindowsRemainActive() {

        LocalFixedWindowLimiter limiter =
            new LocalFixedWindowLimiter(policy, clock::get, 1);

        limiter.checkRequest("user1", RateLimitType.LOGIN);

        // The 1-second and 60-second windows expire,
        // but the 3600-second window remains active
        clock.addAndGet(TimeUnit.SECONDS.toNanos(60));

        limiter.cleanupExpiredWindows();

        assertEquals(1, limiter.storedIdentityCount());

        assertThrows(
            LocalRateLimitCapacityException.class,
            () -> limiter.checkRequest("user2", RateLimitType.LOGIN)
        );
    }

    // Test 6: Fully expired entries return their permits
    @Test
    void shouldReleasePermitWhenAllWindowsExpire() {

        LocalFixedWindowLimiter limiter =
            new LocalFixedWindowLimiter(policy, clock::get, 1);

        limiter.checkRequest("user1", RateLimitType.LOGIN);

        assertThrows(
            LocalRateLimitCapacityException.class,
            () -> limiter.checkRequest("user2", RateLimitType.LOGIN)
        );

        // All three login windows have expired
        clock.addAndGet(TimeUnit.SECONDS.toNanos(3600));

        limiter.cleanupExpiredWindows();

        assertEquals(0, limiter.storedIdentityCount());

        // The released permit is now available
        assertTrue(
            limiter.checkRequest("user2", RateLimitType.LOGIN).allowed()
        );

        assertEquals(1, limiter.storedIdentityCount());
    }

    // Test 7: Repeated cleanup must not create extra permits
    @Test
    void shouldNotReleaseDuplicatePermitsDuringCleanup() {

        LocalFixedWindowLimiter limiter =
            new LocalFixedWindowLimiter(policy, clock::get, 1);

        limiter.checkRequest("user1", RateLimitType.LOGIN);

        clock.addAndGet(TimeUnit.SECONDS.toNanos(3600));

        limiter.cleanupExpiredWindows();
        limiter.cleanupExpiredWindows();
        limiter.cleanupExpiredWindows();

        assertEquals(0, limiter.storedIdentityCount());

        assertTrue(
            limiter.checkRequest("user2", RateLimitType.LOGIN).allowed()
        );

        // Capacity must remain 1 despite repeated cleanup
        assertThrows(
            LocalRateLimitCapacityException.class,
            () -> limiter.checkRequest("user3", RateLimitType.LOGIN)
        );

        assertEquals(1, limiter.storedIdentityCount());
    }

    // Test 8: Concurrent identities compete for limited storage
    @Test
    void shouldNotExceedCapacityUnderConcurrentRequests()
            throws Exception {

        int maxCapacity = 5;
        int totalRequests = 20;

        LocalFixedWindowLimiter limiter =
            new LocalFixedWindowLimiter(
                policy, clock::get, maxCapacity
            );

        ExecutorService executor =
            Executors.newFixedThreadPool(10);

        CountDownLatch startSignal = new CountDownLatch(1);

        List<Future<Boolean>> results = new ArrayList<>();

        try {

            for (int i = 0; i < totalRequests; i++) {

                String key = "user" + i;

                results.add(executor.submit(() -> {

                    startSignal.await();

                    try {
                        return limiter.checkRequest(
                            key, RateLimitType.LOGIN
                        ).allowed();

                    } catch (LocalRateLimitCapacityException e) {
                        return false;
                    }

                }));
            }

            // Allow waiting workers to begin processing
            startSignal.countDown();

            int accepted = 0;
            int rejected = 0;

            for (Future<Boolean> result : results) {

                if (result.get(5, TimeUnit.SECONDS)) {
                    accepted++;
                } else {
                    rejected++;
                }
            }

            assertEquals(5, accepted);
            assertEquals(15, rejected);
            assertEquals(5, limiter.storedIdentityCount());

        } finally {
            executor.shutdownNow();
        }
    }
}