package Jar.ratelimit.algorithm;

public interface RateLimter {
    RateLimitResponse checkRequest(String key);
    
}
