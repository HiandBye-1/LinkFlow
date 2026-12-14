package Jar.ratelimit.policy;

import java.util.Map;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.EnumMap;

@Component
public class RateLimitPolicy {

    private final Map<RateLimitType, List<FixedWindowPolicy>> fixedWindowPolicies;

    //new EnumMap to let the map know all the key present for RateLimitType
    private final Map<RateLimitType, TokenBucketPolicy> tokenBucketPolicies;

    public RateLimitPolicy(){
       Map<RateLimitType, List<FixedWindowPolicy>> temp = new EnumMap<>(RateLimitType.class);
        
       temp.put(RateLimitType.LOGIN, List.of(
            new FixedWindowPolicy(2, 1),
            new FixedWindowPolicy(5, 60),
            new FixedWindowPolicy(20, 3600)
        ));

        //add more endpoint or enum here like RateLimitType.Register for ex

        fixedWindowPolicies = Map.copyOf(temp);
    }

}