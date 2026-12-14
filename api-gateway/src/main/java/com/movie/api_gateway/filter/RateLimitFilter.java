package com.movie.api_gateway.filter;

import com.movie.api_gateway.util.JwtUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class RateLimitFilter implements GlobalFilter, Ordered {
    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    record Rule(String name, int limit, Duration window, boolean perUser) {
    }

    record Check(String key, Rule rule) {
    }

    private final ReactiveStringRedisTemplate redis;
    private final JwtUtils jwtUtils;

    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${app.rate-limit.trust-forwarded-for:false}")
    private boolean trustForwardedFor;

    public RateLimitFilter(ReactiveStringRedisTemplate redis, JwtUtils jwtUtils) {
        this.redis = redis;
        this.jwtUtils = jwtUtils;
    }

    static List<Rule> rulesFor(String path, HttpMethod method) {
        List<Rule> rules = new ArrayList<>();
        if (method == HttpMethod.OPTIONS || method == HttpMethod.GET || method == HttpMethod.HEAD) return rules;
        switch (path) {
            case "/api/v1/auth/login" -> rules.add(new Rule("login", 10, Duration.ofMinutes(1), false));
            case "/api/v1/auth/register" -> rules.add(new Rule("register", 5, Duration.ofMinutes(10), false));
            case "/api/v1/auth/forgot-password" -> rules.add(new Rule("forgot", 5, Duration.ofMinutes(15), false));
            case "/api/v1/auth/reset-password" -> rules.add(new Rule("reset", 10, Duration.ofMinutes(15), false));
            case "/api/v1/auth/refresh" -> rules.add(new Rule("refresh", 30, Duration.ofMinutes(1), false));
            case "/api/v1/booking/hold" -> {
                rules.add(new Rule("hold-ip", 30, Duration.ofMinutes(1), false));
                rules.add(new Rule("hold-user", 10, Duration.ofMinutes(1), true));
            }
            case "/api/v1/payments/vnpay", "/api/v1/payments/checkout" -> {
                rules.add(new Rule("pay-ip", 20, Duration.ofMinutes(1), false));
                rules.add(new Rule("pay-user", 6, Duration.ofMinutes(1), true));
            }
            case "/api/v1/payments/mock/pay" -> rules.add(new Rule("mock-pay", 20, Duration.ofMinutes(1), false));
            case "/api/v1/payments/sepay/return" -> rules.add(new Rule("pay-return", 30, Duration.ofMinutes(1), true));
            case "/api/v1/payments/sepay/ipn", "/api/v1/payments/sepay/webhook" -> rules.add(new Rule("sepay-ipn", 120, Duration.ofMinutes(1), false));
            default -> {
                if (path.startsWith("/api/v1/payments/admin/")) {
                    rules.add(new Rule("payment-admin", 60, Duration.ofMinutes(1), true));
                } else if (path.startsWith("/api/v1/booking/")) {
                    rules.add(new Rule("booking-user", 40, Duration.ofMinutes(1), true));
                } else if (path.startsWith("/api/v1/catalog/")) {
                    rules.add(new Rule("catalog-write", 120, Duration.ofMinutes(1), true));
                } else if (path.startsWith("/api/v1/auth/")) {
                    rules.add(new Rule("auth-other", 30, Duration.ofMinutes(1), false));
                }
            }
        }
        return rules;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled) return chain.filter(exchange);
        ServerHttpRequest request = exchange.getRequest();
        List<Rule> rules = rulesFor(request.getURI().getPath(), request.getMethod());
        if (rules.isEmpty()) return chain.filter(exchange);

        String ip = clientIp(request);
        String userId = userIdOf(request);
        List<Check> checks = new ArrayList<>();
        for (Rule rule : rules) {
            if (rule.perUser()) {
                checks.add(new Check("rl:" + rule.name() + ":" + (userId != null ? "u:" + userId : "ip:" + ip), rule));
            } else {
                checks.add(new Check("rl:" + rule.name() + ":ip:" + ip, rule));
            }
        }

        return Flux.fromIterable(checks)
                .concatMap(c -> hit(c).filter(wait -> wait > 0).map(wait -> new Object[]{c, wait}))
                .next()
                .flatMap(blocked -> {
                    Check c = (Check) blocked[0];
                    long wait = (Long) blocked[1];
                    log.warn("Chặn {} {} - quy tắc {} (ip={}, user={}), chờ {}s",
                            request.getMethod(), request.getURI().getPath(), c.rule().name(), ip, userId, wait);
                    return reject(exchange, wait).then(Mono.just(true));
                })
                .switchIfEmpty(Mono.defer(() -> chain.filter(exchange).then(Mono.just(false))))
                .then()
                .onErrorResume(e -> {
                    if (exchange.getResponse().isCommitted()) return Mono.error(e);
                    log.warn("Không kiểm tra được giới hạn truy cập: {}", e.getMessage());
                    return chain.filter(exchange);
                });
    }

    private Mono<Long> hit(Check c) {
        return redis.opsForValue().increment(c.key())
                .flatMap(count -> {
                    Mono<Boolean> expire = count == 1 ? redis.expire(c.key(), c.rule().window()) : Mono.just(true);
                    if (count <= c.rule().limit()) return expire.thenReturn(0L);
                    return expire.then(redis.getExpire(c.key()))
                            .map(d -> Math.max(1L, d.getSeconds()))
                            .defaultIfEmpty(c.rule().window().getSeconds());
                });
    }

    private Mono<Void> reject(ServerWebExchange exchange, long waitSeconds) {
        var response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(waitSeconds));
        String text = waitSeconds >= 60
                ? "Bạn thao tác quá nhanh. Vui lòng thử lại sau " + ((waitSeconds + 59) / 60) + " phút."
                : "Bạn thao tác quá nhanh. Vui lòng thử lại sau " + waitSeconds + " giây.";
        String body = "{\"error\":\"" + text + "\",\"retryAfter\":" + waitSeconds + "}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private String userIdOf(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) return null;
        String token = header.substring(7);
        try {
            return jwtUtils.validateJwt(token) ? jwtUtils.getClaimsFromJwt(token).get("userId", String.class) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    String clientIp(ServerHttpRequest request) {
        if (trustForwardedFor) {
            String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        }
        var remote = request.getRemoteAddress();
        return remote == null || remote.getAddress() == null ? "unknown" : remote.getAddress().getHostAddress();
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
