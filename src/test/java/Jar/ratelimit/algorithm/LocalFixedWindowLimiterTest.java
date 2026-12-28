package Jar.ratelimit.algorithm;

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

class LocalFixedWindowLimiterTest {

    private LocalFixedWindowLimiter limiter;
    private AtomicLong fakeTime;

    private static final String KEY = "ip:192.168.1.10";

    @BeforeEach
    void setUp() {
        fakeTime = new AtomicLong(0);

        limiter = new LocalFixedWindowLimiter(
                new RateLimitPolicy(),
                fakeTime::get
        );
    }

    private void advanceSeconds(long seconds) {
        fakeTime.addAndGet(
                TimeUnit.SECONDS.toNanos(seconds)
        );
    }

    // Test 1: First request is accepted
    @Test
    void shouldAllowFirstRequest() {

        RateLimitResult result =
                limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertTrue(result.allowed());
        assertEquals(0L, result.retryAfterSeconds());
        assertEquals(1, limiter.storedIdentityCount());
    }

    // Test 2: Short-window limit is enforced
    @Test
    void shouldRejectWhenShortWindowLimitIsReached() {

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        RateLimitResult result =
                limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertFalse(result.allowed());
        assertEquals(1L, result.retryAfterSeconds());
    }

    // Test 3: Expired window resets
    @Test
    void shouldAllowRequestAfterWindowExpires() {

        limiter.checkRequest(KEY, RateLimitType.LOGIN);
        limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertFalse(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        advanceSeconds(1);

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());
    }

    // Test 4: Returns the longest retry duration
    @Test
    void shouldReturnLongestRetryAfter() {

        // Accept 5 requests in each of four 60-second windows.
        // This exhausts the 20-request hourly limit.

        for (int minute = 0; minute < 4; minute++) {

            fakeTime.set(TimeUnit.SECONDS.toNanos(minute * 60L));

            assertTrue(limiter.checkRequest(
                    KEY, RateLimitType.LOGIN).allowed());

            assertTrue(limiter.checkRequest(
                    KEY, RateLimitType.LOGIN).allowed());

            advanceSeconds(1);

            assertTrue(limiter.checkRequest(
                    KEY, RateLimitType.LOGIN).allowed());

            assertTrue(limiter.checkRequest(
                    KEY, RateLimitType.LOGIN).allowed());

            advanceSeconds(1);

            assertTrue(limiter.checkRequest(
                    KEY, RateLimitType.LOGIN).allowed());
        }

        // Current time = 182 seconds.
        // Hourly window expires at 3600 seconds.
        // Remaining duration = 3418 seconds.

        RateLimitResult result =
                limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertFalse(result.allowed());
        assertEquals(3418L, result.retryAfterSeconds());
    }

    // Test 5: Rejected requests do not consume other windows
    @Test
    void shouldNotIncrementOtherWindowsWhenOneIsExhausted() {

        // Exhaust the 1-second window.
        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        // These rejected requests must not consume
        // the 60-second or 3600-second allowances.
        for (int i = 0; i < 10; i++) {
            assertFalse(limiter.checkRequest(
                    KEY, RateLimitType.LOGIN).allowed());
        }

        advanceSeconds(1);

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        advanceSeconds(1);

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        // Exactly 5 accepted requests within 60 seconds.
        RateLimitResult result =
                limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertFalse(result.allowed());
        assertEquals(58L, result.retryAfterSeconds());
    }

    // Test 6: Different identities have independent counters
    @Test
    void shouldMaintainSeparateCountersForDifferentClients() {

        String firstClient = "ip:192.168.1.10";
        String secondClient = "ip:192.168.1.20";

        limiter.checkRequest(firstClient, RateLimitType.LOGIN);
        limiter.checkRequest(firstClient, RateLimitType.LOGIN);

        assertFalse(limiter.checkRequest(
                firstClient, RateLimitType.LOGIN).allowed());

        assertTrue(limiter.checkRequest(
                secondClient, RateLimitType.LOGIN).allowed());

        assertEquals(2, limiter.storedIdentityCount());
    }

    // Test 7: Different endpoint types have independent counters
    @Test
    void shouldMaintainSeparateCountersForDifferentEndpoints() {

        limiter.checkRequest(KEY, RateLimitType.LOGIN);
        limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertFalse(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.REGISTER).allowed());

        assertEquals(2, limiter.storedIdentityCount());
    }

    // Test 8: Concurrent requests cannot exceed the limit
    @Test
    void shouldRespectLimitForConcurrentRequests() throws Exception {

        int totalRequests = 20;

        ExecutorService executor =
                Executors.newFixedThreadPool(8);

        CountDownLatch startLatch = new CountDownLatch(1);

        List<Future<RateLimitResult>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < totalRequests; i++) {

                futures.add(executor.submit(() -> {

                    startLatch.await();

                    return limiter.checkRequest(
                            KEY, RateLimitType.LOGIN);
                }));
            }

            // Release the waiting threads.
            startLatch.countDown();

            int allowed = 0;
            int rejected = 0;

            for (Future<RateLimitResult> future : futures) {

                RateLimitResult result =
                        future.get(5, TimeUnit.SECONDS);

                if (result.allowed()) {
                    allowed++;
                } else {
                    rejected++;
                }
            }

            assertEquals(2, allowed);
            assertEquals(18, rejected);
            assertEquals(1, limiter.storedIdentityCount());

        } finally {
            executor.shutdownNow();
        }
    }

    // Test 9: Cleanup preserves identities with active windows
    @Test
    void shouldPreserveIdentityWhenAnyWindowIsActive() {

        limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertEquals(1, limiter.storedIdentityCount());

        // The 1-second and 60-second windows expire,
        // but the 3600-second window remains active.
        advanceSeconds(60);

        limiter.cleanupExpiredWindows();

        assertEquals(1, limiter.storedIdentityCount());
    }

    // Test 10: Cleanup removes fully expired identities
    @Test
    void shouldRemoveIdentityWhenAllWindowsExpire() {

        limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertEquals(1, limiter.storedIdentityCount());

        advanceSeconds(3600);

        limiter.cleanupExpiredWindows();

        assertEquals(0, limiter.storedIdentityCount());
    }

    // Test 11: A new request recreates an expired identity
    @Test
    void shouldCreateFreshCountersAfterCleanup() {

        limiter.checkRequest(KEY, RateLimitType.LOGIN);
        limiter.checkRequest(KEY, RateLimitType.LOGIN);

        assertFalse(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        advanceSeconds(3600);

        limiter.cleanupExpiredWindows();

        assertEquals(0, limiter.storedIdentityCount());

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        assertTrue(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        assertFalse(limiter.checkRequest(
                KEY, RateLimitType.LOGIN).allowed());

        assertEquals(1, limiter.storedIdentityCount());
    }
}