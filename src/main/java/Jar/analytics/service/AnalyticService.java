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
import Jar.InputValidator.InputValidator;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import Jar.analytics.repository.projection.ClickDetailsProjection;


@Service
public class AnalyticService {
    private final ClickEventRepository clickEventRepository;
    private final UrlMappingRepository urlMappingRepository;
    private final InputValidator inputValidator;
    

    public AnalyticService(ClickEventRepository clickEventRepository,
                            UrlMappingRepository urlMappingRepository,
                            InputValidator inputValidator
                            ){
        this.clickEventRepository = clickEventRepository;
        this.urlMappingRepository = urlMappingRepository;
        this.inputValidator = inputValidator;

    }
    
    public AnalyticSummaryResponse getAnalyticsSummary(String shortUrl) {
        Instant endDate = Instant.now();
        Instant startDate = endDate.minus(30, ChronoUnit.DAYS);

        //verify shortUrl, verify link
        validateUserAccess(shortUrl);
        //after validation

        long totalClicks = clickEventRepository.countByShortUrl(shortUrl);
        Instant latestClickAt = clickEventRepository.findLatestClick(shortUrl);

        List<DailyClickResponse> dailyClicks = clickEventRepository.findDailyClicks(shortUrl, startDate, endDate).stream().map(d -> new DailyClickResponse(d.getClickDate(), d.getClicks())).toList();
        List<ReferrerClickResponse> topReferrers = clickEventRepository.findTopReferrers(shortUrl).stream().map(r -> new ReferrerClickResponse(r.getClicks(), r.getReferrer())).toList();

        SummaryMetricsResponse summary = new SummaryMetricsResponse(shortUrl, totalClicks, startDate, endDate, latestClickAt);
        
        AnalyticSummaryResponse response = new AnalyticSummaryResponse(dailyClicks, topReferrers, summary);

        return response;

    }

    public ClickHistoryResponse getClickHistory(String shortUrl, int page, int size) {
        if(!inputValidator.isValidPageAndSize(page, size)) {
            throw new IllegalArgumentException("Page must be at least 1 and size must be between 1 and 50");
        }
        
        //verify shortUrl, verify link
        validateUserAccess(shortUrl);
        //after validation

        Pageable pageable = PageRequest.of(page - 1, size, Sort.by("clickedAt", "id").descending());
        
        Page<ClickDetailsProjection> clickDetailsPage = clickEventRepository.findByShortUrl(shortUrl, pageable);

        List<ClickDetailResponse> clickDetails = clickDetailsPage.getContent().stream().map(c -> new ClickDetailResponse(c.getClickedAt(), c.getReferrer(), c.getUserAgent())).toList();
        ClickHistoryResponse response = new ClickHistoryResponse(shortUrl, clickDetails, clickDetailsPage.getTotalElements(), clickDetailsPage.getTotalPages(), clickDetailsPage.getNumber() + 1, clickDetailsPage.getSize());
        
        return response;
    }

    private void validateUserAccess(String shortUrl) {
        CustomUserDetails user = (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();//get current user

        Optional<UrlMapping> urlMapping = urlMappingRepository.findByShortUrl(shortUrl); 
        if( urlMapping.isEmpty()) throw new ShortCodeNotFoundException("Url link not found");


        int id = urlMapping.get().getOwner().getId();
        if(user.getUserId() != id) throw new AccessDeniedException("Please request access from the owner");
    }

}
