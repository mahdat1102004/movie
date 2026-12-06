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

/**
 * Chặn gọi thẳng vào service (bỏ qua gateway) với các API ghi dữ liệu.
 * - GET: công khai (xem phim, rạp, suất chiếu, sơ đồ ghế).
 * - POST/PUT/PATCH/DELETE: bắt buộc có X-Gateway-Secret (gateway đã kiểm JWT + quyền ADMIN)
 *   và X-User-Role = ADMIN.
 */
@Component
public class ServiceAccessFilter extends OncePerRequestFilter {

    @Value("${app.gateway-secret}")
    private String gatewaySecret;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/v1/catalog")
                || HttpMethod.GET.matches(request.getMethod())
                || HttpMethod.OPTIONS.matches(request.getMethod());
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

    /** So sánh thời gian hằng số để tránh dò secret qua thời gian phản hồi */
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
