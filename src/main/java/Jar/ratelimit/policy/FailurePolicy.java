package Jar.ratelimit.policy;

//what should each endpoint do if redis failed
public enum FailurePolicy{
    FAIL_OPEN,
    FAIL_CLOSED,
    LOCAL_FALLBACK//in plan: might implement this due to aviability and redis dependency
};