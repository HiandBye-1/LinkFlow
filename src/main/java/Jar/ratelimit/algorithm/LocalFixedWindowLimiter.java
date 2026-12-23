package Jar.ratelimit.algorithm;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;
import Jar.ratelimit.dto.RateLimitResult;

@Component
public class LocalFixedWindowLimiter implements RateLimiter{
    private final RateLimitPolicy rateLimitPolicy;

    public LocalFixedWindowLimiter(RateLimitPolicy rateLimitPolicy){
        this.rateLimitPolicy = rateLimitPolicy;
    }

    @Override
    public RateLimitResult checkRequest(String key, RateLimitType type){
        
    }
}
