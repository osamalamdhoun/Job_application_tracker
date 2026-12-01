package com.jobtracker.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {
    private record Window(long start, int count) {}
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equals(request.getMethod()) && (request.getContextPath() + "/api/auth/login").equals(request.getRequestURI()));
    }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        long now = Instant.now().getEpochSecond();
        if (windows.size() > 10000) windows.entrySet().removeIf(e -> now - e.getValue().start() >= 60);
        Window window = windows.compute(request.getRemoteAddr(), (key, old) ->
            old == null || now - old.start() >= 60 ? new Window(now, 1) : new Window(old.start(), old.count() + 1));
        if (window.count() > 10) {
            response.setStatus(429); response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.setHeader("Retry-After", Long.toString(Math.max(1, 60 - (now - window.start()))));
            response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Too Many Requests\",\"status\":429,\"detail\":\"Too many login attempts.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
