package Jar.analytics.dto;
import java.time.Instant;
import java.util.List;

public class AnalyticSummaryResponse {
    private final String shortUrl;
    private final long totalClicks;
    private final Instant periodStart;
    private final Instant periodEnd;
    private final List<DailyClickResponse> dailyClicks;
    private final List<ReferrerClickResponse> topReferrers;
    private final Instant latestClickAt;

    public AnalyticSummaryResponse(String shortUrl, long totalClicks, Instant periodStart, Instant periodEnd, List<DailyClickResponse> dailyClicks, List<ReferrerClickResponse> topReferrers, Instant latestClickAt) {
        this.shortUrl = shortUrl;
        this.totalClicks = totalClicks;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.dailyClicks = dailyClicks;
        this.topReferrers = topReferrers;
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

    public List<DailyClickResponse> getDailyClicks() {
        return dailyClicks;
    }

    public List<ReferrerClickResponse> getTopReferrers() {
        return topReferrers;
    }

    public Instant getLatestClickAt() {
        return latestClickAt;
    }
    

}
