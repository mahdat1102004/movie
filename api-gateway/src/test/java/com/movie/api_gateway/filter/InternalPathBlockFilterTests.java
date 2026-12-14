package com.movie.api_gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import static org.assertj.core.api.Assertions.assertThat;

class InternalPathBlockFilterTests {
    private final InternalPathBlockFilter filter = new InternalPathBlockFilter();

    private RecordingChain run(String path, MockServerWebExchange[] out) {
        RecordingChain chain = new RecordingChain();
        MockServerWebExchange ex = MockServerWebExchange.from(MockServerHttpRequest.method(org.springframework.http.HttpMethod.GET, java.net.URI.create("http://localhost" + path)).build());
        filter.filter(ex, chain).block();
        out[0] = ex;
        return chain;
    }

    @Test
    void chanDuongDanNoiBoVaLachDuongDan() {
        for (String path : new String[]{
                "/api/v1/booking/internal/bookings/1",
                "/api/v1/auth/INTERNAL/users",
                "/api/v1/booking/x%2Finternal",
                "/api/v1/catalog/../booking/internal"}) {
            MockServerWebExchange[] out = new MockServerWebExchange[1];
            RecordingChain chain = run(path, out);
            assertThat(out[0].getResponse().getStatusCode()).as(path).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(chain.calls).as(path).isZero();
        }
    }

    @Test
    void duongDanBinhThuong_duocDiTiep() {
        MockServerWebExchange[] out = new MockServerWebExchange[1];
        RecordingChain chain = run("/api/v1/catalog/movies", out);
        assertThat(chain.calls).isEqualTo(1);
        assertThat(out[0].getResponse().getStatusCode()).isNull();
    }
}
