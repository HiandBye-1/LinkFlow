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

    private final Map<RateLimitType, FailurePolicy> failurePolicy;



    public RateLimitPolicy(){
        //policy set up for fixed window
       Map<RateLimitType, List<FixedWindowPolicy>> temp = new EnumMap<>(RateLimitType.class);
        
       temp.put(RateLimitType.LOGIN, List.of(
            new FixedWindowPolicy(2, 1),
            new FixedWindowPolicy(5, 60),
            new FixedWindowPolicy(20, 3600)));

        temp.put(RateLimitType.REGISTER, List.of(
            new FixedWindowPolicy(3, 60),
            new FixedWindowPolicy(10, 3600)));

        temp.put(RateLimitType.EMAIL_REQUEST, List.of(
            new FixedWindowPolicy(1, 60),
            new FixedWindowPolicy(5, 3600)));

        temp.put(RateLimitType.OTP_VERIFY, List.of(
            new FixedWindowPolicy(5, 60),
            new FixedWindowPolicy(20, 3600)));

        //policy setup for bucket
        Map<RateLimitType, TokenBucketPolicy> temp2 = new EnumMap<>(RateLimitType.class);

        temp2.put(RateLimitType.URL_SHORTEN, new TokenBucketPolicy(5, 1, 10));
        temp2.put(RateLimitType.REDIRECT, new TokenBucketPolicy(30, 5, 1));
        temp2.put(RateLimitType.ANALYTICS, new TokenBucketPolicy(5, 1, 5));
        temp2.put(RateLimitType.CSRF, new TokenBucketPolicy(10, 1, 2));
        temp2.put(RateLimitType.PROFILE, new TokenBucketPolicy(10, 1, 2));
    
        
        //
        Map<RateLimitType, FailurePolicy> temp3 = new EnumMap<>(RateLimitType.class);
        temp3.put(RateLimitType.LOGIN, FailurePolicy.LOCAL_FALLBACK);
        temp3.put(RateLimitType.REGISTER, FailurePolicy.LOCAL_FALLBACK);
        temp3.put(RateLimitType.EMAIL_REQUEST, FailurePolicy.FAIL_CLOSED);
        temp3.put(RateLimitType.OTP_VERIFY, FailurePolicy.FAIL_CLOSED);
        temp3.put(RateLimitType.URL_SHORTEN, FailurePolicy.LOCAL_FALLBACK);
        temp3.put(RateLimitType.REDIRECT, FailurePolicy.FAIL_OPEN);
        temp3.put(RateLimitType.ANALYTICS, FailurePolicy.LOCAL_FALLBACK);
        temp3.put(RateLimitType.PROFILE, FailurePolicy.FAIL_OPEN);
        temp3.put(RateLimitType.CSRF, FailurePolicy.FAIL_OPEN);



        //copying all the infos into the main policies/maps
        fixedWindowPolicies = Map.copyOf(temp);
        tokenBucketPolicies = Map.copyOf(temp2);
        failurePolicy       = Map.copyOf(temp3);

        //validate whether all the endpoint in enum is validated in either rate limiting method or not
        validatePolicies();
    }

    public TokenBucketPolicy returnTokenBucketPolicy(RateLimitType type){
        TokenBucketPolicy save = tokenBucketPolicies.get(type);
        if(save==null) throw new IllegalStateException("This endpoint doesn't use Token Bucket policy: "+type);
        return save;
    }

    public List<FixedWindowPolicy> returnFixedWindowPolicy(RateLimitType type){ 
        List<FixedWindowPolicy> save = fixedWindowPolicies.get(type);
        if(save==null) throw new IllegalStateException("This endpoint doesn't use fixed window policy: "+type);
        return save;
    }

    public FailurePolicy returnFailurePolicy(RateLimitType type){
        FailurePolicy save = failurePolicy.get(type);
        if(save == null) throw new IllegalStateException("This endpoint was not added for redis failure policy");
        return save;
    }

    public boolean isFixedWindow(RateLimitType type){
        return fixedWindowPolicies.containsKey(type);
    }

    public boolean isTokenBucket(RateLimitType type){
        return tokenBucketPolicies.containsKey(type);
    }

    public boolean hasFailurePolicy(RateLimitType type){
        return failurePolicy.containsKey(type);
    }


    private void validatePolicies(){
        for(RateLimitType type: RateLimitType.values()){
            boolean isToken = isTokenBucket(type);
            boolean isWindow = isFixedWindow(type);
            boolean isFailurePolicy = hasFailurePolicy(type);
            if(isToken == isWindow) throw new IllegalStateException("Invalid rate limit configuration for: " + type);
            if(!isFailurePolicy) throw new IllegalStateException("Missing Failure Policy for "+type);
        }
    }



}