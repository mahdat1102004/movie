package com.movie.api_gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class RecordingChain implements GatewayFilterChain {
    ServerWebExchange passed;
    int calls;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange) {
        passed = exchange;
        calls++;
        return Mono.empty();
    }
}
