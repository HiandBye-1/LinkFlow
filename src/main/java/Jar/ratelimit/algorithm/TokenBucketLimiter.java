package Jar.ratelimit.algorithm;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;
import Jar.ratelimit.policy.TokenBucketPolicy;
import java.util.*;
import org.springframework.data.redis.core.script.DefaultRedisScript;

@Component
public class TokenBucketLimiter implements RateLimiter{
    private final RateLimitPolicy policy;
    private final StringRedisTemplate redis;
    private static final String BUCKET_TOKEN_SCRIPT = """
        -- Retrieve policy
        local capacity = tonumber(ARGV[1])
        local refillRate = tonumber(ARGV[2])
        local refillInterval = tonumber(ARGV[3])

        -- Retrieve current Redis time in milliseconds
        local redisTime = redis.call('TIME')
        local now = tonumber(redisTime[1]) * 1000
                + math.floor(tonumber(redisTime[2]) / 1000)

        local refillIntervalMs = refillInterval * 1000

        -- Retrieve existing bucket state
        local bucket = redis.call('HMGET', KEYS[1], 'tokens', 'lastRefill')
        local tokens = tonumber(bucket[1])
        local lastRefill = tonumber(bucket[2])

        -- Initialize missing bucket or validate existing bucket
        if not bucket[1] and not bucket[2]
                and redis.call('EXISTS', KEYS[1]) == 0 then

            tokens = capacity
            lastRefill = now

        elseif tokens == nil or lastRefill == nil
                or tokens < 0 or tokens > capacity
                or tokens ~= math.floor(tokens)
                or lastRefill < 0
                or lastRefill > 9007199254740991
                or lastRefill ~= math.floor(lastRefill) then

            return redis.error_reply("ERR Invalid token bucket state")

        end

        -- Calculate completed refill intervals
        local elapsed = math.max(0, now - lastRefill)
        local intervals = math.floor(elapsed / refillIntervalMs)

        if intervals > 0 then
            tokens = math.min(capacity, tokens + intervals * refillRate)
            lastRefill = lastRefill + intervals * refillIntervalMs
        end

        -- Decide whether to allow the request
        local allowed = 0
        local retryAfter = 0

        if tokens >= 1 then
            tokens = tokens - 1
            allowed = 1
        else
            local remainingMs = lastRefill + refillIntervalMs - now
            retryAfter = math.max(1, math.ceil(remainingMs / 1000))
        end

        -- Calculate the time required to refill the bucket completely
        local missingTokens = capacity - tokens
        local intervalsToFull = math.ceil(missingTokens / refillRate)

        local ttlMs = math.max(
            1,
            lastRefill + intervalsToFull * refillIntervalMs - now
        )

        -- Validate expiration before modifying Redis
        if ttlMs > 9007199254740991
                or ttlMs ~= math.floor(ttlMs) then
            return redis.error_reply("ERR Invalid bucket expiration")
        end

        -- Save the updated bucket
        redis.call('HSET', KEYS[1],
            'tokens', tokens,
            'lastRefill', string.format('%.0f', lastRefill)
        )

        -- Expire the bucket when it would become completely full
        redis.call('PEXPIRE', KEYS[1], string.format('%.0f', ttlMs))

        return {allowed, retryAfter}
        """;
    private final DefaultRedisScript<List> tokenBucketScript = new DefaultRedisScript<>(BUCKET_TOKEN_SCRIPT, List.class);

    public TokenBucketLimiter(RateLimitPolicy policy, StringRedisTemplate redis){
        this.policy = policy;
        this.redis = redis;
    }

    @Override
    public RateLimitResult checkRequest(String key, RateLimitType type){
        TokenBucketPolicy temp = policy.returnTokenBucketPolicy(type);
        String redisKey = "ratelimit:bucket:"+type+":"+key;
        List<String> arguments = new ArrayList<>();

        arguments.add(temp.capacity()+"");
        arguments.add(temp.refillRate()+"");
        arguments.add(temp.refillIntervalSeconds()+"");


        List<?> result = redis.execute(tokenBucketScript, List.of(redisKey), arguments.toArray());
        
        if(result == null || result.size() != 2) throw new IllegalStateException("Invalid rate limit script result (check lua script or redis key creation)");

        //redis return value in form of {1,0} or {0, MaxRetry}
        long allowed = ((Number) result.get(0)).longValue();
        long retryAfter = ((Number) result.get(1)).longValue();

        return new RateLimitResult(allowed == 1, retryAfter);
        
    }

}