package Jar.ratelimit.algorithm;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import Jar.ratelimit.policy.FixedWindowPolicy;
import Jar.ratelimit.policy.RateLimitPolicy;
import Jar.ratelimit.policy.RateLimitType;
import Jar.ratelimit.dto.RateLimitResult;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import java.util.function.LongSupplier;



@Component
public class LocalFixedWindowLimiter implements RateLimiter{
    private final RateLimitPolicy rateLimitPolicy;
    private final ConcurrentHashMap<String, List<WindowState>> counters = new ConcurrentHashMap<>();
    private final LongSupplier clock; //for better testing
    

    @Autowired // used to make 2 constructor
    //normal: 1 parameter for normal operation;
    public LocalFixedWindowLimiter(RateLimitPolicy rateLimitPolicy){
        this(rateLimitPolicy, System::nanoTime);
    }

    //Additonal: 2 parameter for testing to create artifical system time
    LocalFixedWindowLimiter(RateLimitPolicy rateLimitPolicy, LongSupplier clock) {
    this.rateLimitPolicy = rateLimitPolicy;
    this.clock = clock;
    }



    private record WindowState(int count, long expiresAtNanos){}


    @Override
    public RateLimitResult checkRequest(String key, RateLimitType type){
        String mapKey = type+":"+key;
        List<FixedWindowPolicy> policies = rateLimitPolicy.returnFixedWindowPolicy(type);

        //to satisfy the lambda due to it only accept FINAL reference of an object
        AtomicReference<RateLimitResult> result = new AtomicReference<>();
        counters.compute(mapKey, (k, states) ->{

            List<WindowState> temp = new ArrayList<>();

            //now format something like this 150_000_000_000
            long now = clock.getAsLong(); //same as System.nanoTime();

            //check current counters or current user attempts
            for(int i = 0 ; i < policies.size(); i++){
                if(states==null || now - states.get(i).expiresAtNanos() >= 0) temp.add(new WindowState(0, now));
                else temp.add(states.get(i));
            }
            


            boolean rejected = false;
            long maxRetryNanoes = 0;

            for(int i = 0 ; i< policies.size(); i++){
                //if tries is equal or more than limit allow
                if(temp.get(i).count() >= policies.get(i).limit()){
                    rejected = true;
                    maxRetryNanoes = Math.max(maxRetryNanoes, temp.get(i).expiresAtNanos()-now);
                }
            }

            if(rejected){
                long retryAfter = (long) Math.ceil(maxRetryNanoes / 1_000_000_000.0);
                result.set(new RateLimitResult(false, retryAfter));
                return states;
            }


            //if everything is still valid then add 1 request to the current
        
            for(int i = 0 ; i< temp.size(); i++){
                if(temp.get(i).count() == 0){
                    long expiresAt = now + TimeUnit.SECONDS.toNanos(policies.get(i).windowSeconds());
                    temp.set(i, new WindowState(1, expiresAt ));
                }else{
                    temp.set(i, new WindowState(temp.get(i).count()+1, temp.get(i).expiresAtNanos()));
                }
            }


            result.set(new RateLimitResult(true,0));
            return List.copyOf(temp);
        });

        return result.get();//return the result after lambda have done
    }


    //fixed delay = how many seconds after the one before, initial delay = the delay time after the method first run
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void cleanupExpiredWindows(){
        for(String key: counters.keySet()){
            counters.computeIfPresent(key, (k, states) ->{
                long now = clock.getAsLong();

                for(WindowState window: states){
                    //still active
                    if(now - window.expiresAtNanos() < 0) return states;
                }

                //if doen't return states yet meaning there all windows are invalid, 
                // remove key
                return null;

            });
        }
    }

    int storedIdentityCount(){//method for testing, check for all the keys
        return counters.size();
    }
}
