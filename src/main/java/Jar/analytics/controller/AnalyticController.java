package Jar.analytics.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import Jar.analytics.service.AnalyticService;
import Jar.analytics.dto.AnalyticSummaryResponse;
import org.springframework.web.bind.annotation.GetMapping;

@RestController 
public class AnalyticController {
    private final AnalyticService analyticService;

    public AnalyticController(AnalyticService analyticService) {
        this.analyticService = analyticService;
    }

    @GetMapping("/url/{shortUrl}/analytics/summary")
    public AnalyticSummaryResponse getAnalyticsSummary(@PathVariable String shortUrl) {
        return analyticService.getAnalyticsSummary(shortUrl);
    }

}
