package Jar.analytics.repository.projection;
import java.time.LocalDate;
public interface DailyClickProjection {//to store result from databse

    LocalDate getClickDate();
    Long getClicks();
}