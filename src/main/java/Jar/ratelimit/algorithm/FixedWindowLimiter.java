package Jar.ratelimit.algorithm;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;

@Component
public class FixedWindowLimiter implements RateLimiter {
    
    private final RateLimitPolicy policy;
    private final StringRedisTemplate redis;

    public FixedWindowLimiter(RateLimitPolicy policy, StringRedisTemplate redis){
        this.policy = policy;
        this.redis = redis; 

    }
    
    
    
    
    public RateLimitResult checkRequest(String key, RateLimitType type){

    }
}