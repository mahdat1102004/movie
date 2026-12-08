package com.movie.notification_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Component
public class UserClient {

    private final RestClient restClient;

    public UserClient(@Value("${app.auth-service-url}") String authUrl, @Value("${app.internal-secret}") String secret) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(authUrl).requestFactory(factory)
                .defaultHeader("X-Internal-Secret", secret).build();
    }

    public UserInfo find(String userId) {
        UserInfo user = restClient.get().uri("/internal/users/{id}", userId).retrieve().body(UserInfo.class);
        if (user == null || user.email() == null || user.email().isBlank()) {
            throw new IllegalStateException("Không lấy được email của người dùng " + userId);
        }
        return user;
    }

    public record UserInfo(String id, String userName, String email, String role) {
    }
}
