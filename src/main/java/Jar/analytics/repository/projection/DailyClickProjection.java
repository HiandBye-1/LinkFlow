package Jar.analytics.repository.projection;
import java.time.LocalDate;
public interface DailyClickProjection {

    LocalDate getClickDate();
    Long getClicks();
}