package Jar.ratelimit.policy;

public enum RateLimitType {
    LOGIN,
    REGISTER,
    EMAIL_REQUEST,
    OTP_VERIFY,
    URL_SHORTEN,
    REDIRECT,
    ANALYTICS,
    PROFILE,
    CSRF
}
