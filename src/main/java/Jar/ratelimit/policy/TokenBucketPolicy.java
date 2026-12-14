package Jar.ratelimit.policy;

public record TokenBucketPolicy(int capacity, int refillRate, long refillIntervalSeconds) {
    public TokenBucketPolicy{
        if(capacity <= 0) throw new IllegalArgumentException("Capacity must be positive");
        if(refillRate <= 0) throw new IllegalArgumentException("Refill rate must be positive");
        if(refillRate > capacity) throw new IllegalArgumentException("Refill rate is higher than current capacity");
        if(refillIntervalSeconds <= 0) throw new IllegalArgumentException("seconds must be positive");
    }
}
