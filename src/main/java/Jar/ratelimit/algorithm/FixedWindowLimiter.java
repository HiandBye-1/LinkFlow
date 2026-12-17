package Jar.ratelimit.algorithm;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import Jar.ratelimit.dto.RateLimitResult;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;
import java.util.List;
import java.util.ArrayList;
import Jar.ratelimit.policy.FixedWindowPolicy;
import org.springframework.data.redis.core.script.DefaultRedisScript;


@Component
public class FixedWindowLimiter implements RateLimiter {
    
    private final RateLimitPolicy policy;
    private final StringRedisTemplate redis;



    //lua script for redis atomic operation
    //first for = check all keys whether the 
    private static final String FIXED_WINDOW_SCRIPT = """
                local maxRetry = 0
                local rejected = false
                local keysToRepair = {}

                for i = 1, #KEYS do
                    local limit = tonumber(ARGV[2 * i - 1])
                    local rawCount = redis.call('GET', KEYS[i]) or "0"

                    if rawCount ~= "0" and not string.match(rawCount, "^[1-9][0-9]*$") then
                        return redis.error_reply("ERR Invalid rate limit counter")
                    end

                    local count = tonumber(rawCount)

                    local ttl = redis.call('TTL', KEYS[i])
                    local duration = tonumber(ARGV[2 * i])

                    if ttl == -1 then
                        table.insert(keysToRepair, i)
                        ttl = duration
                    end

                    if count >= limit then
                        rejected = true
                        maxRetry = math.max(maxRetry, ttl)
                    end
                end

                for _, i in ipairs(keysToRepair) do
                    local duration = tonumber(ARGV[2 * i])
                    redis.call('EXPIRE', KEYS[i], duration)
                end

                if rejected then
                    return {0, math.max(1,maxRetry)}
                end

                for i = 1, #KEYS do
                    local count = redis.call('INCR', KEYS[i])
                    local duration = tonumber(ARGV[2 * i])

                    if count == 1 then
                        redis.call('EXPIRE', KEYS[i], duration)
                    end
                end

                return {1, 0}

                """;
    private final DefaultRedisScript<List> fixedWindowScript = new DefaultRedisScript<>(FIXED_WINDOW_SCRIPT, List.class);

    public FixedWindowLimiter(RateLimitPolicy policy, StringRedisTemplate redis){
        this.policy = policy;
        this.redis = redis; 

    }
    
    
    
    @Override 
    public RateLimitResult checkRequest(String key, RateLimitType type){
        List<String> redisKeys = new ArrayList<>();
        List<FixedWindowPolicy> temp = policy.returnFixedWindowPolicy(type);
        List<String> arguments = new ArrayList<>();

        for(int i = 0; i < temp.size(); i++){
            redisKeys.add("ratelimit:"+type+":"+key+":"+ temp.get(i).windowSeconds());
            arguments.add(temp.get(i).limit()+"");
            arguments.add(temp.get(i).windowSeconds()+"");
        }

                                       //the script      //the key   //the ARGV ex, ARGV[1] = limit   ARGV[2] = duration then 3 = limit, 4= duration if more
        List<?> result = redis.execute(fixedWindowScript, redisKeys, arguments.toArray());
        
        if(result == null || result.size() != 2) throw new IllegalStateException("Invalid rate limit script result (check lua script or redis key creation)");

        //redis return value in form of {1,0} or {0, MaxRetry}
        long allowed = ((Number) result.get(0)).longValue();
        long retryAfter = ((Number) result.get(1)).longValue();


        return new RateLimitResult(allowed == 1, retryAfter);
    }
}