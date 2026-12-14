package Jar.ratelimit.policy;

public record FixedWindowPolicy (int limit, long windowSeconds){

    public FixedWindowPolicy{
        if(limit <= 0) throw new IllegalArgumentException("Limit must be positive");
        if(windowSeconds <= 0) throw new IllegalArgumentException("Window duration must be positive");
    }
}
