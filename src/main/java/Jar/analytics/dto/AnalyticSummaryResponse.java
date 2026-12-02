package Jar.analytics.dto;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"summary", "topReferrers", "dailyClicks"})
public class AnalyticSummaryResponse {
    private final SummaryMetricsResponse summary;
    private final List<DailyClickResponse> dailyClicks;
    private final List<ReferrerClickResponse> topReferrers;

    
    public AnalyticSummaryResponse(List<DailyClickResponse> dailyClicks, List<ReferrerClickResponse> topReferrers, SummaryMetricsResponse summary) {
        this.dailyClicks = dailyClicks;
        this.topReferrers = topReferrers;
        this.summary = summary;

    }


    public List<DailyClickResponse> getDailyClicks() {
        return dailyClicks;
    }

    public List<ReferrerClickResponse> getTopReferrers() {
        return topReferrers;
    }

    public SummaryMetricsResponse getSummary() {
        return summary;
    }



}
