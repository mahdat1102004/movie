package com.movie.payment_service;

import com.movie.payment_service.messaging.PaymentEvent;
import com.movie.payment_service.messaging.PaymentEventPublisher;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@TestConfiguration
public class TestConfig {
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 10, 0);

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock();
    }

    @Bean
    @Primary
    public RecordingPublisher recordingPublisher() {
        return new RecordingPublisher();
    }

    public static class RecordingPublisher extends PaymentEventPublisher {
        public final List<PaymentEvent> events = Collections.synchronizedList(new ArrayList<>());
        public final List<String> resent = Collections.synchronizedList(new ArrayList<>());

        RecordingPublisher() {
            super(null);
        }

        @Override
        public void send(PaymentEvent event) {
            events.add(event);
        }

        @Override
        public void resendRaw(String queue, String body) {
            resent.add(queue + "|" + body);
        }

        public List<String> types() {
            return events.stream().map(PaymentEvent::type).toList();
        }
    }

    public static class MutableClock extends Clock {
        private Instant instant = NOW.atZone(ZONE).toInstant();

        public void reset() {
            instant = NOW.atZone(ZONE).toInstant();
        }

        public void advance(Duration d) {
            instant = instant.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
