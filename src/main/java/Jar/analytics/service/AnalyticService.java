package Jar.analytics.service;
import Jar.analytics.repository.ClickEventRepository;
import Jar.analytics.dto.*;
import java.util.List;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import Jar.security.dto.CustomUserDetails;
import Jar.url.repository.UrlMappingRepository;
import Jar.url.entities.UrlMapping;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import Jar.exception.ShortCodeNotFoundException;

@Service
public class AnalyticService {
    private final ClickEventRepository clickEventRepository;
    private final UrlMappingRepository urlMappingRepository;


    public AnalyticService(ClickEventRepository clickEventRepository,
                            UrlMappingRepository urlMappingRepository) {
        this.clickEventRepository = clickEventRepository;
        this.urlMappingRepository = urlMappingRepository;

    }
    
    public AnalyticSummaryResponse getAnalyticsSummary(String shortUrl) {
        Instant endDate = Instant.now();
        Instant startDate = endDate.minus(30, ChronoUnit.DAYS);

        //verify shortUrl, verify link
        CustomUserDetails user = (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();//get current user

        Optional<UrlMapping> urlMapping = urlMappingRepository.findByShortUrl(shortUrl); 
        if( urlMapping.isEmpty()) throw new ShortCodeNotFoundException("Url link not found");


        int id = urlMapping.get().getOwner().getId();
        if(user.getUserId() != id) throw new AccessDeniedException("Please request access from the owner");


            

        //after validation
        long totalClicks = clickEventRepository.countByShortUrl(shortUrl);
        Instant latestClickAt = clickEventRepository.findLatestClick(shortUrl);

        List<DailyClickResponse> dailyClicks = clickEventRepository.findDailyClicks(shortUrl, startDate, endDate).stream().map(d -> new DailyClickResponse(d.getClickDate(), d.getClicks())).toList();
        List<ReferrerClickResponse> topReferrers = clickEventRepository.findTopReferrers(shortUrl).stream().map(r -> new ReferrerClickResponse(r.getClicks(), r.getReferrer())).toList();

        SummaryMetricsResponse summary = new SummaryMetricsResponse(shortUrl, totalClicks, startDate, endDate, latestClickAt);
        
        AnalyticSummaryResponse response = new AnalyticSummaryResponse(dailyClicks, topReferrers, summary);

        return response;

    }
}
