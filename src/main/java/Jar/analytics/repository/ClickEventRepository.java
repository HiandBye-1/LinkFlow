package Jar.analytics.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import Jar.analytics.entities.ClickEvent;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import Jar.analytics.repository.projection.DailyClickProjection;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {
    long countByShortUrl(String shortUrl);
    @Query(value = "    SELECT DATE(clicked_at) AS clickDate, COUNT(*) AS clicks\n" + //
                "    FROM click_events\n" + 
                "    WHERE short_url = :shortUrl\n" + 
                "      AND clicked_at >= :startDate\n" + 
                "    GROUP BY DATE(clicked_at)\n" + 
                "    ORDER BY DATE(clicked_at) ASC", nativeQuery= true)

    List<DailyClickProjection> findDailyClicks(@Param("shortUrl") String shortUrl, @Param("startDate") Instant startDate);

}
