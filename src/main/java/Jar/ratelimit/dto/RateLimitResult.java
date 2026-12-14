package Jar.ratelimit.dto;

//auto constructor, getter methods, final private fields(allowed, retryAfterSeconds)
//getter methods allowed(), retryAfterSeconds()
public record RateLimitResult (boolean allowed,long retryAfterSeconds){
}
