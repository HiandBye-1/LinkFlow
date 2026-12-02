package Jar.analytics.service;
import Jar.analytics.repository.ClickEventRepository;
import Jar.analytics.dto.*;
import java.util.List;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

@Service
public class AnalyticService {
    private final ClickEventRepository clickEventRepository;


    public AnalyticService(ClickEventRepository clickEventRepository) {
        this.clickEventRepository = clickEventRepository;

    }
    
    public AnalyticSummaryResponse getAnalyticsSummary(String shortUrl) {
        Instant endDate = Instant.now();
        Instant startDate = endDate.minus(30, ChronoUnit.DAYS);
        long totalClicks = clickEventRepository.countByShortUrl(shortUrl);
        Instant latestClickAt = clickEventRepository.findLatestClick(shortUrl);

        List<DailyClickResponse> dailyClicks = clickEventRepository.findDailyClicks(shortUrl, startDate, endDate).stream().map(d -> new DailyClickResponse(d.getClickDate(), d.getClicks())).toList();
        List<ReferrerClickResponse> topReferrers = clickEventRepository.findTopReferrers(shortUrl).stream().map(r -> new ReferrerClickResponse(r.getClicks(), r.getReferrer())).toList();

        SummaryMetricsResponse summary = new SummaryMetricsResponse(shortUrl, totalClicks, startDate, endDate, latestClickAt);
        
        AnalyticSummaryResponse response = new AnalyticSummaryResponse(dailyClicks, topReferrers, summary);

        return response;

    }
}
