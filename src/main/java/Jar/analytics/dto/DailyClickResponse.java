package Jar.analytics.dto;

import java.time.LocalDate;


public class DailyClickResponse {
    private final LocalDate date;//localdate because sql return LocalDate type
    private final long clicks;
    public DailyClickResponse(LocalDate date, long clicks) {
        this.date = date;
        this.clicks = clicks;
    }
    public LocalDate getDate() {
        return date;
    }
    public long getClicks() {
        return clicks;
    }
}
