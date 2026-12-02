package Jar.analytics.dto;

import java.time.Instant;


public class SummaryMetricsResponse {
    private final String shortUrl;
    private final long totalClicks;
    private final Instant periodStart;
    private final Instant periodEnd;
    private final Instant latestClickAt;

    public SummaryMetricsResponse(String shortUrl, long totalClicks, Instant periodStart, Instant periodEnd, Instant latestClickAt) {
        this.shortUrl = shortUrl;
        this.totalClicks = totalClicks;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.latestClickAt = latestClickAt;
    }

    public String getShortUrl() {
        return shortUrl;
    }

    public long getTotalClicks() {
        return totalClicks;
    }

    public Instant getPeriodStart() {
        return periodStart;
    }

    public Instant getPeriodEnd() {
        return periodEnd;
    }

    public Instant getLatestClickAt() {
        return latestClickAt;
    }
}
