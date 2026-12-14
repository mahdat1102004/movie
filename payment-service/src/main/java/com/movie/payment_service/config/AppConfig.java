package com.movie.payment_service.config;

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

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Bean
    public Clock clock() {
        return Clock.system(ZONE);
    }

    @Bean
    public RestClient bookingRestClient(@Value("${app.booking-service-url}") String url,
                                        @Value("${app.internal-secret}") String internalSecret) {
        return RestClient.builder().baseUrl(url).requestFactory(factory(3, 8))
                .defaultHeader("X-Internal-Secret", internalSecret)
                .build();
    }

    @Bean
    public RestClient vnpayRestClient() {
        return RestClient.builder().requestFactory(factory(5, 15)).build();
    }

    @Bean
    public OpenAPI paymentServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Payment Service API")
                .version("v1")
                .description("Thanh toán qua SePay hoặc VNPay, đối soát giao dịch định kỳ, hoàn tiền và quản lý sự cố."));
    }

    private static SimpleClientHttpRequestFactory factory(int connectSeconds, int readSeconds) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(connectSeconds));
        factory.setReadTimeout(Duration.ofSeconds(readSeconds));
        return factory;
    }
}
