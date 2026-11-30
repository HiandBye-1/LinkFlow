package Jar.analytics.dto;

public class ReferrerClickResponse {
    private final long clicks;
    private final String referrer;

    public ReferrerClickResponse(long clicks, String referrer) {
        this.clicks = clicks;
        this.referrer = referrer;
    }

    public long getClicks() {
        return clicks;
    }

    public String getReferrer() {
        return referrer;
    }
}
