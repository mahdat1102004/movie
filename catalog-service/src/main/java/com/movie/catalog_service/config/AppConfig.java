package com.movie.catalog_service.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class AppConfig {
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @Bean
    public OpenAPI catalogServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Catalog Service API")
                .version("v1")
                .description("Phim, rạp, phòng chiếu, sơ đồ ghế, suất chiếu. "
                        + "GET công khai; POST/PUT/PATCH/DELETE cần token ADMIN và phải đi qua API Gateway (cổng 8080)."));
    }
}
