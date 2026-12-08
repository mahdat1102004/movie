package com.movie.payment_service.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class ServiceAccessFilter extends OncePerRequestFilter {

    public static final String PREFIX = "/api/v1/payments";

    @Value("${app.gateway-secret}")
    private String gatewaySecret;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (!uri.startsWith(PREFIX) || HttpMethod.OPTIONS.matches(request.getMethod())) return true;
        return uri.equals(PREFIX + "/vnpay/ipn") || uri.equals(PREFIX + "/sepay/ipn") || uri.equals(PREFIX + "/sepay/webhook") || uri.equals(PREFIX + "/vnpay/return") || uri.startsWith(PREFIX + "/mock/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!matches(gatewaySecret, request.getHeader("X-Gateway-Secret"))) {
            reject(response, HttpServletResponse.SC_FORBIDDEN, "Chỉ được gọi qua API Gateway");
            return;
        }
        if (!StringUtils.hasText(request.getHeader("X-User-Id"))) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Bạn cần đăng nhập");
            return;
        }
        if (request.getRequestURI().startsWith(PREFIX + "/admin")
                && !"ADMIN".equalsIgnoreCase(request.getHeader("X-User-Role"))) {
            reject(response, HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền quản trị");
            return;
        }
        chain.doFilter(request, response);
    }

    static boolean matches(String expected, String provided) {
        if (expected == null || provided == null) return false;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
    }

    private static void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
