package Jar.exception;

public class LocalRateLimitCapacityException extends RuntimeException{
    public LocalRateLimitCapacityException(String message){
        super(message);
    }
}
