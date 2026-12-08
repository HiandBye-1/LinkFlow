package Jar.analytics.dto;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"shortUrl", "currentPage", "pageSize", "totalPages", "totalElements", "clicks"})

public class ClickHistoryResponse {
    private final String shortUrl;
    private final List<ClickDetailResponse> clicks;
    private final long totalElements;
    private final int totalPages;
    private final int currentPage;
    private final int pageSize;

    public ClickHistoryResponse(String shortUrl, List<ClickDetailResponse> clicks, long totalElements, int totalPages, int currentPage, int pageSize) {
        this.shortUrl = shortUrl;
        this.clicks = List.copyOf(clicks);
        this.totalElements = totalElements;
        this.totalPages = totalPages;
        this.currentPage = currentPage;
        this.pageSize = pageSize;
    }

    public String getShortUrl() {
        return shortUrl;
    }

    public List<ClickDetailResponse> getClicks() {
        return clicks;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public int getPageSize() {
        return pageSize;
    }



}
