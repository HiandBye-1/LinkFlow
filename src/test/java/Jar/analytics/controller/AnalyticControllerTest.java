package Jar.analytics.controller;

import Jar.analytics.dto.ClickHistoryResponse;
import Jar.analytics.service.AnalyticService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AnalyticControllerTest {

    @Mock
    private AnalyticService analyticService;

    private MockMvc mockMvc;

    private static final String SHORT_URL = "7urG5x";

    private static final String ENDPOINT =
        "/url/" + SHORT_URL + "/analytics/clicks";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .standaloneSetup(new AnalyticController(analyticService))
            .build();
    }

    @Test
    void shouldUseDefaultPaginationParameters() throws Exception {
        ClickHistoryResponse response = new ClickHistoryResponse(
            SHORT_URL,
            List.of(),
            0L,
            0,
            1,
            20
        );

        when(analyticService.getClickHistory(SHORT_URL, 1, 20))
            .thenReturn(response);

        mockMvc.perform(get(ENDPOINT))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shortUrl").value(SHORT_URL))
            .andExpect(jsonPath("$.currentPage").value(1))
            .andExpect(jsonPath("$.pageSize").value(20))
            .andExpect(jsonPath("$.totalElements").value(0))
            .andExpect(jsonPath("$.totalPages").value(0))
            .andExpect(jsonPath("$.clicks").isEmpty());

        verify(analyticService)
            .getClickHistory(SHORT_URL, 1, 20);
    }

    @Test
    void shouldAcceptCustomPaginationParameters() throws Exception {
        ClickHistoryResponse response = new ClickHistoryResponse(
            SHORT_URL,
            List.of(),
            0L,
            0,
            3,
            20
        );

        when(analyticService.getClickHistory(SHORT_URL, 3, 20))
            .thenReturn(response);

        mockMvc.perform(
                get(ENDPOINT)
                    .param("page", "3")
                    .param("size", "20")
            )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentPage").value(3))
            .andExpect(jsonPath("$.pageSize").value(20));

        verify(analyticService)
            .getClickHistory(SHORT_URL, 3, 20);
    }

    @Test
    void shouldRejectNonNumericPage() throws Exception {
        mockMvc.perform(
                get(ENDPOINT).param("page", "abc")
            )
            .andExpect(status().isBadRequest());

        verifyNoInteractions(analyticService);
    }

    @Test
    void shouldRejectNonNumericSize() throws Exception {
        mockMvc.perform(
                get(ENDPOINT).param("size", "abc")
            )
            .andExpect(status().isBadRequest());

        verifyNoInteractions(analyticService);
    }
}