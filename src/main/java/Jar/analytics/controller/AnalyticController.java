package Jar.analytics.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import Jar.analytics.service.AnalyticService;
import Jar.analytics.dto.AnalyticSummaryResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import Jar.analytics.dto.ClickHistoryResponse;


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

    @GetMapping("/url/{shortUrl}/analytics/clicks")
    public ClickHistoryResponse getClickHistory(@PathVariable String shortUrl, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return analyticService.getClickHistory(shortUrl, page, size);
    }

}
