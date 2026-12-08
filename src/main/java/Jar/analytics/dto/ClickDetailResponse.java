package Jar.analytics.dto;
import java.time.Instant;

public class ClickDetailResponse {
    private final Instant clickedAt;
    private final String referrer;
    private final String userAgent;

    public ClickDetailResponse(Instant clickedAt, String referrer, String userAgent) {
        this.clickedAt = clickedAt;
        this.referrer = referrer;
        this.userAgent = userAgent;
    }

    public Instant getClickedAt() {
        return clickedAt;
    }

    public String getReferrer() {
        return referrer;
    }

    public String getUserAgent() {
        return userAgent;
    }

    
}
