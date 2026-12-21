package com.example.vivuviet.unit;

import com.example.vivuviet.security.RequestCorrelationFilter;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestCorrelationFilterTest {

    private final RequestCorrelationFilter filter = new RequestCorrelationFilter();

    @AfterEach
    void cleanMdc() {
        MDC.clear();
    }

    @Test
    void generatesUuid_whenHeaderMissing_andEchoesHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/chuyen");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcInside = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> mdcInside.set(MDC.get(RequestCorrelationFilter.MDC_KEY)));

        String echoed = response.getHeader(RequestCorrelationFilter.HEADER);
        assertThat(echoed).isNotBlank();
        assertThat(mdcInside.get()).isEqualTo(echoed);
        assertThat(MDC.get(RequestCorrelationFilter.MDC_KEY)).isNull();
    }

    @Test
    void echoesClientProvidedRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/dat-cho");
        request.addHeader(RequestCorrelationFilter.HEADER, "client-id-42");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertThat(response.getHeader(RequestCorrelationFilter.HEADER)).isEqualTo("client-id-42");
    }

    @Test
    void regeneratesId_whenClientSendsBlankOrTooLong() throws Exception {
        MockHttpServletRequest blank = new MockHttpServletRequest();
        blank.addHeader(RequestCorrelationFilter.HEADER, "   ");
        MockHttpServletResponse blankResponse = new MockHttpServletResponse();
        filter.doFilter(blank, blankResponse, (req, res) -> {
        });

        String tooLong = "x".repeat(65);
        MockHttpServletRequest tooLongRequest = new MockHttpServletRequest();
        tooLongRequest.addHeader(RequestCorrelationFilter.HEADER, tooLong);
        MockHttpServletResponse tooLongResponse = new MockHttpServletResponse();
        filter.doFilter(tooLongRequest, tooLongResponse, (req, res) -> {
        });

        assertThat(blankResponse.getHeader(RequestCorrelationFilter.HEADER)).isNotEqualTo("   ").hasSize(36);
        assertThat(tooLongResponse.getHeader(RequestCorrelationFilter.HEADER)).isNotEqualTo(tooLong).hasSize(36);
    }

    @Test
    void twoRequests_getDifferentGeneratedIds() throws Exception {
        MockHttpServletResponse first = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest(), first, (req, res) -> {
        });
        MockHttpServletResponse second = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest(), second, (req, res) -> {
        });

        assertThat(first.getHeader(RequestCorrelationFilter.HEADER))
                .isNotEqualTo(second.getHeader(RequestCorrelationFilter.HEADER));
    }

    @Test
    void mdcCleared_evenWhenChainThrows() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
                    MDC.put(RequestCorrelationFilter.MDC_KEY, "inside");
                    throw new ServletException("boom");
                }))
                .isInstanceOf(ServletException.class)
                .hasMessage("boom");

        assertThat(MDC.get(RequestCorrelationFilter.MDC_KEY)).isNull();
        assertThat(response.getHeader(RequestCorrelationFilter.HEADER)).isNotBlank();
    }

    @Test
    void mdcCleared_evenWhenChainThrowsIO() throws IOException, ServletException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
                    throw new IOException("io boom");
                }))
                .isInstanceOf(IOException.class);

        assertThat(MDC.get(RequestCorrelationFilter.MDC_KEY)).isNull();
    }
}
