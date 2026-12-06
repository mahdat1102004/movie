package com.movie.booking_service.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

@Configuration
public class AppConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @Bean
    public RestClient catalogRestClient(@Value("${app.catalog-service-url}") String catalogUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(catalogUrl).requestFactory(factory).build();
    }

    @Bean
    public OpenAPI bookingServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Booking Service API")
                .version("v1")
                .description("Sơ đồ ghế theo suất chiếu, giữ ghế 10 phút bằng Redis, quản lý đơn đặt vé. "
                        + "Các API cần đăng nhập phải đi qua API Gateway (cổng 8080)."));
    }
}
