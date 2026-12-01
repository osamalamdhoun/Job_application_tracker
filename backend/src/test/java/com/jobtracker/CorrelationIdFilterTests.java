package com.jobtracker;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTests {
    @Test
    void acceptsSafeIdAndClearsContext() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader("X-Correlation-ID", "request-123");
        new CorrelationIdFilter().doFilter(request, response, (req, res) ->
                assertEquals("request-123", MDC.get("correlation_id")));
        assertEquals("request-123", response.getHeader("X-Correlation-ID"));
        assertNull(MDC.get("correlation_id"));
    }

    @Test
    void replacesUnsafeIdAndClearsContextOnFailure() {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader("X-Correlation-ID", "bad id");
        assertThrows(IllegalStateException.class, () -> new CorrelationIdFilter().doFilter(request, response,
                (req, res) -> { throw new IllegalStateException("test"); }));
        assertNotEquals("bad id", response.getHeader("X-Correlation-ID"));
        assertNull(MDC.get("correlation_id"));
    }
}
