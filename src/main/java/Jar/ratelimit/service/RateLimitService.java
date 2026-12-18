package Jar.ratelimit.service;

import org.springframework.stereotype.Service;

import Jar.ratelimit.algorithm.FixedWindowLimiter;
import Jar.ratelimit.algorithm.TokenBucketLimiter;
import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;

@Service
public class RateLimitService {
    private final RateLimitPolicy policy;
    private final FixedWindowLimiter windowLimiter;
    private final TokenBucketLimiter tokenBucketLimiter;
    
    public RateLimitService(RateLimitPolicy policy,  FixedWindowLimiter windowLimiter, TokenBucketLimiter tokenBucketLimiter){
        this.policy = policy;
        this.windowLimiter = windowLimiter;
        this.tokenBucketLimiter = tokenBucketLimiter;
    }

    public RateLimitResult checkRequest(String key, RateLimitType type){
        if(key == null || key.isBlank()) throw new IllegalArgumentException("The key is invalid for rate limiting");

        if(policy.isFixedWindow(type)) return windowLimiter.checkRequest(key, type);
        else if(policy.isTokenBucket(type)) return tokenBucketLimiter.checkRequest(key, type);
        else throw new IllegalStateException("This endpoint hasn't added to the limiter types");
    }

}
