package Jar.analytics.repository;

import Jar.analytics.entities.ClickEvent;
import Jar.analytics.repository.projection.ClickDetailsProjection;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.sql.init.mode=never"
})
class ClickEventRepositoryTest {

    @Autowired
    private ClickEventRepository clickEventRepository;

    private static final String SHORT_URL = "7urG5x";

    private ClickEvent saveClick(
        String shortUrl,
        Instant clickedAt,
        String referrer
    ) {
        ClickEvent event = new ClickEvent();

        event.setShortUrl(shortUrl);
        event.setClickedAt(clickedAt);
        event.setReferrer(referrer);
        event.setUserAgent("Mozilla/5.0");

        return clickEventRepository.saveAndFlush(event);
    }

    @Test
    void shouldRetrieveSortedAndPaginatedProjections() {
        Instant earlier =
            Instant.parse("2026-12-09T10:00:00Z");

        Instant later =
            Instant.parse("2026-12-09T11:00:00Z");

        saveClick(SHORT_URL, earlier, "Earlier");
        saveClick(SHORT_URL, later, "First");
        saveClick(SHORT_URL, later, "Second");

        saveClick("other1", later, "Unrelated");

        Sort sort = Sort.by("clickedAt", "id").descending();

        Pageable firstPageable = PageRequest.of(0, 2, sort);

        Page<ClickDetailsProjection> firstPage =
            clickEventRepository.findByShortUrl(
                SHORT_URL, firstPageable
            );

        assertEquals(3L, firstPage.getTotalElements());
        assertEquals(2, firstPage.getTotalPages());
        assertEquals(2, firstPage.getContent().size());

        assertEquals(
            "Second",
            firstPage.getContent().get(0).getReferrer()
        );

        assertEquals(
            "First",
            firstPage.getContent().get(1).getReferrer()
        );

        assertEquals(
            later,
            firstPage.getContent().get(0).getClickedAt()
        );

        assertEquals(
            "Mozilla/5.0",
            firstPage.getContent().get(0).getUserAgent()
        );

        Pageable secondPageable = PageRequest.of(1, 2, sort);

        Page<ClickDetailsProjection> secondPage =
            clickEventRepository.findByShortUrl(
                SHORT_URL, secondPageable
            );

        assertEquals(1, secondPage.getContent().size());

        assertEquals(
            "Earlier",
            secondPage.getContent().get(0).getReferrer()
        );
    }

    @Test
    void shouldReturnEmptyPageWhenNoRecordsMatch() {
        Pageable pageable = PageRequest.of(
            0, 10, Sort.by("clickedAt", "id").descending()
        );

        Page<ClickDetailsProjection> result =
            clickEventRepository.findByShortUrl(
                SHORT_URL, pageable
            );

        assertTrue(result.getContent().isEmpty());
        assertEquals(0L, result.getTotalElements());
        assertEquals(0, result.getTotalPages());
    }
}