package com.movie.api_gateway.filter;

import com.movie.api_gateway.TestJwt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimitFilterTests {
    private final Map<String, Long> counters = new ConcurrentHashMap<>();
    private ReactiveStringRedisTemplate redis;
    private RateLimitFilter filter;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(ReactiveStringRedisTemplate.class);
        ReactiveValueOperations<String, String> ops = mock(ReactiveValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.increment(anyString())).thenAnswer(inv -> Mono.just(counters.merge(inv.getArgument(0), 1L, Long::sum)));
        when(redis.expire(anyString(), any(Duration.class))).thenReturn(Mono.just(true));
        when(redis.getExpire(anyString())).thenReturn(Mono.just(Duration.ofSeconds(42)));
        filter = new RateLimitFilter(redis, TestJwt.jwtUtils());
        ReflectionTestUtils.setField(filter, "enabled", true);
    }

    private MockServerWebExchange send(MockServerHttpRequest.BaseBuilder<?> b, RecordingChain chain) {
        MockServerWebExchange ex = MockServerWebExchange.from(b.remoteAddress(new InetSocketAddress("10.0.0.5", 5000)).build());
        filter.filter(ex, chain).block();
        return ex;
    }

    @Test
    void quyTacTheoDuongDan() {
        assertThat(RateLimitFilter.rulesFor("/api/v1/auth/login", HttpMethod.POST)).extracting(RateLimitFilter.Rule::limit).containsExactly(10);
        assertThat(RateLimitFilter.rulesFor("/api/v1/booking/hold", HttpMethod.POST)).extracting(RateLimitFilter.Rule::name).containsExactly("hold-ip", "hold-user");
        assertThat(RateLimitFilter.rulesFor("/api/v1/catalog/movies", HttpMethod.GET)).isEmpty();
        assertThat(RateLimitFilter.rulesFor("/api/v1/auth/login", HttpMethod.OPTIONS)).isEmpty();
    }

    @Test
    void dangNhapLanThu11TrongMotPhut_bi429KemRetryAfter() {
        RecordingChain chain = new RecordingChain();
        for (int i = 0; i < 10; i++) {
            MockServerWebExchange ok = send(MockServerHttpRequest.post("/api/v1/auth/login"), chain);
            assertThat(ok.getResponse().getStatusCode()).isNull();
        }
        MockServerWebExchange blocked = send(MockServerHttpRequest.post("/api/v1/auth/login"), chain);
        assertThat(chain.calls).isEqualTo(10);
        assertThat(blocked.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(blocked.getResponse().getHeaders().getFirst("Retry-After")).isEqualTo("42");
        assertThat(blocked.getResponse().getBodyAsString().block()).contains("42 giây");
    }

    @Test
    void giuGhe_dungKhoaTheoTaiKhoan() {
        RecordingChain chain = new RecordingChain();
        String token = "Bearer " + TestJwt.token("user-77", "khach77", "USER");
        for (int i = 0; i < 11; i++) {
            send(MockServerHttpRequest.post("/api/v1/booking/hold").header("Authorization", token), chain);
        }
        assertThat(counters).containsEntry("rl:hold-user:u:user-77", 11L);
        assertThat(chain.calls).isEqualTo(10);
    }

    @Test
    void khongTinXForwardedForKhiChuaBat() {
        RecordingChain chain = new RecordingChain();
        send(MockServerHttpRequest.post("/api/v1/auth/login").header("X-Forwarded-For", "1.2.3.4"), chain);
        assertThat(counters).containsKey("rl:login:ip:10.0.0.5").doesNotContainKey("rl:login:ip:1.2.3.4");
        ReflectionTestUtils.setField(filter, "trustForwardedFor", true);
        send(MockServerHttpRequest.post("/api/v1/auth/login").header("X-Forwarded-For", "1.2.3.4, 9.9.9.9"), chain);
        assertThat(counters).containsKey("rl:login:ip:1.2.3.4");
    }

    @Test
    void redisLoi_vanChoDiTiep() {
        when(redis.opsForValue().increment(anyString())).thenReturn(Mono.error(new IllegalStateException("redis down")));
        RecordingChain chain = new RecordingChain();
        send(MockServerHttpRequest.post("/api/v1/auth/login"), chain);
        assertThat(chain.calls).isEqualTo(1);
    }

    @Test
    void tatGioiHan_khongDemGi() {
        ReflectionTestUtils.setField(filter, "enabled", false);
        RecordingChain chain = new RecordingChain();
        for (int i = 0; i < 20; i++) send(MockServerHttpRequest.post("/api/v1/auth/login"), chain);
        assertThat(chain.calls).isEqualTo(20);
        assertThat(counters).isEmpty();
    }
}
