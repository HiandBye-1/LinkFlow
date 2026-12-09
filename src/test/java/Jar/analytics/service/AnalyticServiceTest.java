package Jar.analytics.service;

import Jar.InputValidator.InputValidator;
import Jar.analytics.dto.ClickHistoryResponse;
import Jar.analytics.repository.ClickEventRepository;
import Jar.analytics.repository.projection.ClickDetailsProjection;
import Jar.auth.entities.NormalUser;
import Jar.exception.ShortCodeNotFoundException;
import Jar.security.dto.CustomUserDetails;
import Jar.url.entities.UrlMapping;
import Jar.url.repository.UrlMappingRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AnalyticServiceTest {

    @Mock
    private ClickEventRepository clickEventRepository;

    @Mock
    private UrlMappingRepository urlMappingRepository;

    private AnalyticService analyticService;

    private static final String SHORT_URL = "7urG5x";
    private static final int USER_ID = 1;

    @BeforeEach
    void setUp() {
        analyticService = new AnalyticService(
            clickEventRepository,
            urlMappingRepository,
            new InputValidator()
        );

        CustomUserDetails user = new CustomUserDetails(
            USER_ID, "testUser", "testPassword", List.of()
        );

        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(
                user, null, user.getAuthorities()
            )
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockOwnership(int ownerId) {
        NormalUser owner = mock(NormalUser.class);
        UrlMapping mapping = mock(UrlMapping.class);

        when(owner.getId()).thenReturn(ownerId);
        when(mapping.getOwner()).thenReturn(owner);

        when(urlMappingRepository.findByShortUrl(SHORT_URL))
            .thenReturn(Optional.of(mapping));
    }

    private Pageable createPageable(int page, int size) {
        return PageRequest.of(
            page - 1,
            size,
            Sort.by("clickedAt", "id").descending()
        );
    }

    @Test
    void shouldReturnClickHistory() {
        mockOwnership(USER_ID);

        Pageable pageable = createPageable(2, 10);

        ClickDetailsProjection projection =
            mock(ClickDetailsProjection.class);

        Instant clickedAt =
            Instant.parse("2026-12-09T17:30:00Z");

        when(projection.getClickedAt()).thenReturn(clickedAt);
        when(projection.getReferrer()).thenReturn("https://google.com");
        when(projection.getUserAgent()).thenReturn("Mozilla/5.0");

        Page<ClickDetailsProjection> result = new PageImpl<>(
            List.of(projection),
            pageable,
            11
        );

        when(clickEventRepository.findByShortUrl(SHORT_URL, pageable))
            .thenReturn(result);

        ClickHistoryResponse response =
            analyticService.getClickHistory(SHORT_URL, 2, 10);

        assertEquals(SHORT_URL, response.getShortUrl());
        assertEquals(2, response.getCurrentPage());
        assertEquals(10, response.getPageSize());
        assertEquals(11L, response.getTotalElements());
        assertEquals(2, response.getTotalPages());
        assertEquals(1, response.getClicks().size());

        assertEquals(
            clickedAt,
            response.getClicks().get(0).getClickedAt()
        );

        assertEquals(
            "https://google.com",
            response.getClicks().get(0).getReferrer()
        );

        assertEquals(
            "Mozilla/5.0",
            response.getClicks().get(0).getUserAgent()
        );

        verify(clickEventRepository)
            .findByShortUrl(SHORT_URL, pageable);
    }

    @ParameterizedTest
    @CsvSource({
        "0, 10",
        "-1, 10",
        "1, 0",
        "1, -1",
        "1, 51",
        "1, 100000"
    })
    void shouldRejectInvalidPagination(int page, int size) {
        assertThrows(
            IllegalArgumentException.class,
            () -> analyticService.getClickHistory(
                SHORT_URL, page, size
            )
        );

        verifyNoInteractions(urlMappingRepository);
        verifyNoInteractions(clickEventRepository);
    }

    @Test
    void shouldReturnEmptyHistoryWhenNoClicksExist() {
        mockOwnership(USER_ID);

        Pageable pageable = createPageable(1, 10);

        when(clickEventRepository.findByShortUrl(SHORT_URL, pageable))
            .thenReturn(Page.empty(pageable));

        ClickHistoryResponse response =
            analyticService.getClickHistory(SHORT_URL, 1, 10);

        assertTrue(response.getClicks().isEmpty());
        assertEquals(0L, response.getTotalElements());
        assertEquals(0, response.getTotalPages());
        assertEquals(1, response.getCurrentPage());
        assertEquals(10, response.getPageSize());
    }

    @Test
    void shouldReturnEmptyHistoryForOutOfRangePage() {
        mockOwnership(USER_ID);

        Pageable pageable = createPageable(10, 20);

        Page<ClickDetailsProjection> result = new PageImpl<>(
            List.of(),
            pageable,
            35
        );

        when(clickEventRepository.findByShortUrl(SHORT_URL, pageable))
            .thenReturn(result);

        ClickHistoryResponse response =
            analyticService.getClickHistory(SHORT_URL, 10, 20);

        assertTrue(response.getClicks().isEmpty());
        assertEquals(35L, response.getTotalElements());
        assertEquals(2, response.getTotalPages());
        assertEquals(10, response.getCurrentPage());
        assertEquals(20, response.getPageSize());
    }

    @Test
    void shouldRejectNonexistentShortUrl() {
        when(urlMappingRepository.findByShortUrl(SHORT_URL))
            .thenReturn(Optional.empty());

        assertThrows(
            ShortCodeNotFoundException.class,
            () -> analyticService.getClickHistory(SHORT_URL, 1, 10)
        );

        verifyNoInteractions(clickEventRepository);
    }

    @Test
    void shouldRejectNonOwner() {
        mockOwnership(2);

        assertThrows(
            AccessDeniedException.class,
            () -> analyticService.getClickHistory(SHORT_URL, 1, 10)
        );

        verifyNoInteractions(clickEventRepository);
    }

    @ParameterizedTest
    @CsvSource({
        "1, 1",
        "1, 50"
    })
    void shouldAcceptPaginationBoundaries(int page, int size) {
        mockOwnership(USER_ID);

        Pageable pageable = createPageable(page, size);

        when(clickEventRepository.findByShortUrl(SHORT_URL, pageable))
            .thenReturn(Page.empty(pageable));

        ClickHistoryResponse response =
            analyticService.getClickHistory(SHORT_URL, page, size);

        assertEquals(page, response.getCurrentPage());
        assertEquals(size, response.getPageSize());
    }
}