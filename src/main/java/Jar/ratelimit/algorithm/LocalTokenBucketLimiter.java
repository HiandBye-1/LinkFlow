package Jar.ratelimit.algorithm;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitType;
import Jar.ratelimit.policy.TokenBucketPolicy;
import java.util.concurrent.TimeUnit;

//check localFixedWindow for more explanations
@Component
public class LocalTokenBucketLimiter implements RateLimiter{
    private final RateLimitPolicy rateLimitPolicy;
    private final Semaphore capacity;
    private static final int MAX_CAPACITY = 100_000;
    private final LongSupplier clock;

    private final ConcurrentHashMap<String, TokenState> counters= new ConcurrentHashMap<>();

    
    @Autowired
    public LocalTokenBucketLimiter(RateLimitPolicy rateLimitPolicy){
        this(rateLimitPolicy, System::nanoTime);
    }

    LocalTokenBucketLimiter(RateLimitPolicy rateLimitPolicy, LongSupplier clock){
        this(rateLimitPolicy, clock, MAX_CAPACITY);
    }

    LocalTokenBucketLimiter(RateLimitPolicy rateLimitPolicy, LongSupplier clock, int maxCapacity){
        this.rateLimitPolicy = rateLimitPolicy;
        this.clock = clock;
        if(maxCapacity <= 0) throw new IllegalArgumentException("ERROR: Semaphore value is non-positive");
        capacity = new Semaphore(maxCapacity);
    }

    private record TokenState(int tokens, long lastRefillNanos){}

    @Override
    public RateLimitResult checkRequest(String key, RateLimitType type){
        String mapKey =  type+":"+key;
        TokenBucketPolicy policy = rateLimitPolicy.returnTokenBucketPolicy(type);

        AtomicReference<RateLimitResult> result = new AtomicReference<>();
        counters.compute(mapKey, (k,state) ->
        {
            long now = clock.getAsLong();
            int token;
            long lastRefill;

            //if key doesn't exists yet
            if(state == null){
                token = policy.capacity();
                lastRefill = now;
            }else{//if exists
                token = state.tokens();
                lastRefill = state.lastRefillNanos();
            }

            //convert from seconds to nanosec 
            long refillIntervalNanoes = TimeUnit.SECONDS.toNanos(policy.refillIntervalSeconds());
            //current server time in stopwatch - the refill time in stopwatch
            long elapsed = now - lastRefill;
            //calculate # of completed supposedly filled during that time
            long intervals = elapsed / refillIntervalNanoes;


            if(intervals > 0){//meaning the bucket have completed a refill or more during that time
                //totalToken
                long totalTokens = intervals * policy.refillRate()+ token;
                token = (int)Math.min(policy.capacity(), totalTokens);
                lastRefill = lastRefill + intervals * refillIntervalNanoes;
            }

            //
            if(token >= 1){
                token--;
                result.set(new RateLimitResult(true, 0));
            }else{
                result.set(new RateLimitResult(false, TimeUnit.NANOSECONDS.toSeconds(lastRefill - now )+ policy.refillIntervalSeconds()));
            }
            
            
            return new TokenState(token, lastRefill);
        });
        return result.get();
    }
}
