package Jar.ratelimit.algorithm;
import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitType;
public interface RateLimiter {
    RateLimitResult checkRequest(String key, RateLimitType type);
    
}
