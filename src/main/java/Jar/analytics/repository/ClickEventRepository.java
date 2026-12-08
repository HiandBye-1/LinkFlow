package Jar.analytics.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import Jar.analytics.entities.ClickEvent;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import Jar.analytics.repository.projection.DailyClickProjection;
import Jar.analytics.repository.projection.ReferrerClickProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import Jar.analytics.repository.projection.ClickDetailsProjection;
public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {
    long countByShortUrl(String shortUrl);

    @Query(value = "    SELECT DATE(clicked_at) AS clickDate, COUNT(*) AS clicks\n" + 
                "    FROM click_events\n" + 
                "    WHERE short_url = :shortUrl\n" + 
                "      AND clicked_at >= :startDate AND clicked_at < :endDate\n" + //open ended time range
                "    GROUP BY DATE(clicked_at)\n" + 
                "    ORDER BY DATE(clicked_at) ASC", nativeQuery= true)

    List<DailyClickProjection> findDailyClicks(@Param("shortUrl") String shortUrl, @Param("startDate") Instant startDate, @Param("endDate") Instant endDate);

    @Query(value = "SELECT COALESCE(NULLIF(referrer, ''), 'Direct / Unknown') AS referrer, "+
                    "COUNT(*) AS clicks "+
                    "FROM click_events "+
                    "WHERE short_url = :shortUrl "+
                    "GROUP BY COALESCE(NULLIF(referrer, ''), 'Direct / Unknown') "+
                    "ORDER BY clicks DESC, referrer ASC "+
                    "LIMIT 5 ", nativeQuery = true)
    List<ReferrerClickProjection> findTopReferrers(@Param("shortUrl") String shortUrl);

    @Query(value = "SELECT MAX(c.clickedAt) "+
                   "FROM ClickEvent c "+
                   "WHERE c.shortUrl = :shortUrl")
    Instant findLatestClick(@Param("shortUrl") String shortUrl);
    
    ////////////// for detailed click history
    Page<ClickDetailsProjection> findByShortUrl(String shortUrl, Pageable pageable);

}
