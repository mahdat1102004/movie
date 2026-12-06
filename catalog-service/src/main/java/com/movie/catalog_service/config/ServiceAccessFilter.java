package com.movie.catalog_service.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class ServiceAccessFilter extends OncePerRequestFilter {
    @Value("${app.gateway-secret}")
    private String gatewaySecret;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (!uri.startsWith("/api/v1/catalog") || HttpMethod.OPTIONS.matches(request.getMethod())) return true;
        return HttpMethod.GET.matches(request.getMethod()) && !uri.startsWith("/api/v1/catalog/admin");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!secretMatches(gatewaySecret, request.getHeader("X-Gateway-Secret"))) {
            reject(response, "Chỉ được gọi qua API Gateway");
            return;
        }
        if (!"ADMIN".equalsIgnoreCase(request.getHeader("X-User-Role"))) {
            reject(response, "Bạn không có quyền quản trị");
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean secretMatches(String expected, String provided) {
        if (expected == null || provided == null) return false;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
    }

    private static void reject(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
