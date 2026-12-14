package com.movie.api_gateway.filter;

import com.movie.api_gateway.TestJwt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticationFilterTests {
    private GatewayFilter filter;
    private RecordingChain chain;

    @BeforeEach
    void setUp() {
        AuthenticationFilter factory = new AuthenticationFilter();
        ReflectionTestUtils.setField(factory, "jwtUtils", TestJwt.jwtUtils());
        ReflectionTestUtils.setField(factory, "gatewaySecret", "gw-secret");
        filter = factory.apply(new AuthenticationFilter.Config());
        chain = new RecordingChain();
    }

    private MockServerWebExchange run(MockServerHttpRequest.BaseBuilder<?> builder) {
        MockServerWebExchange exchange = MockServerWebExchange.from(builder.build());
        filter.filter(exchange, chain).block();
        return exchange;
    }

    private static String bearer(String role) {
        return "Bearer " + TestJwt.token("u-1", "khach01", role);
    }

    @Test
    void khongCoToken_tra401() {
        MockServerWebExchange ex = run(MockServerHttpRequest.get("/api/v1/booking/my"));
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(chain.calls).isZero();
    }

    @Test
    void sai_dinhDangBearer_tra401() {
        MockServerWebExchange ex = run(MockServerHttpRequest.get("/api/v1/booking/my").header("Authorization", "Basic abc"));
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void tokenGiaMao_kySaiKhoa_tra401() {
        String forged = TestJwt.token(TestJwt.OTHER_SECRET, "u-1", "hacker", "ADMIN", 60_000);
        MockServerWebExchange ex = run(MockServerHttpRequest.get("/api/v1/catalog/admin/overview").header("Authorization", "Bearer " + forged));
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(chain.calls).isZero();
    }

    @Test
    void tokenHetHan_tra401() {
        String expired = TestJwt.token(TestJwt.SECRET, "u-1", "khach01", "USER", -1_000);
        MockServerWebExchange ex = run(MockServerHttpRequest.get("/api/v1/booking/my").header("Authorization", "Bearer " + expired));
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void khachVaoTrangQuanTri_tra403() {
        for (String path : new String[]{"/api/v1/catalog/admin/overview", "/api/v1/booking/admin/stats", "/api/v1/payments/admin/incidents"}) {
            MockServerWebExchange ex = run(MockServerHttpRequest.get(path).header("Authorization", bearer("USER")));
            assertThat(ex.getResponse().getStatusCode()).as(path).isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(chain.calls).isZero();
    }

    @Test
    void khachSuaPhim_tra403() {
        MockServerWebExchange ex = run(MockServerHttpRequest.method(HttpMethod.DELETE, "/api/v1/catalog/movies/m1").header("Authorization", bearer("USER")));
        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void adminVaoTrangQuanTri_duocChuyenTiep() {
        run(MockServerHttpRequest.get("/api/v1/catalog/admin/overview").header("Authorization", bearer("ADMIN")));
        assertThat(chain.calls).isEqualTo(1);
        assertThat(chain.passed.getRequest().getHeaders().getFirst("X-User-Role")).isEqualTo("ADMIN");
    }

    @Test
    void tokenHopLe_ghiDeHeaderGiaMaoVaGanKhoaGateway() {
        run(MockServerHttpRequest.post("/api/v1/booking/hold")
                .header("Authorization", bearer("USER"))
                .header("X-User-Role", "ADMIN")
                .header("X-User-Id", "nguoi-khac")
                .header("X-Gateway-Secret", "doan-bua"));
        assertThat(chain.calls).isEqualTo(1);
        var headers = chain.passed.getRequest().getHeaders();
        assertThat(headers.get("X-User-Role")).containsExactly("USER");
        assertThat(headers.get("X-User-Id")).containsExactly("u-1");
        assertThat(headers.get("X-User-Name")).containsExactly("khach01");
        assertThat(headers.get("X-Gateway-Secret")).containsExactly("gw-secret");
    }

    @Test
    void preflightOptions_khongCanToken() {
        run(MockServerHttpRequest.options("/api/v1/booking/hold"));
        assertThat(chain.calls).isEqualTo(1);
    }
}
