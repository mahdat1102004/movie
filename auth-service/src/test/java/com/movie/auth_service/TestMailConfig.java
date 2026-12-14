package com.movie.auth_service;

import com.movie.auth_service.service.MailService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@TestConfiguration
public class TestMailConfig {
    public record Sent(String to, String subject, String text) {
    }

    public static class RecordingMailService extends MailService {
        private final List<Sent> sent = new CopyOnWriteArrayList<>();

        public List<Sent> sent() {
            return sent;
        }

        public RecordingMailService() {
            super(new JavaMailSenderImpl());
        }

        @Override
        public void send(String to, String subject, String text) {
            sent.add(new Sent(to, subject, text));
        }
    }

    @Bean
    @Primary
    public RecordingMailService recordingMailService() {
        return new RecordingMailService();
    }
}
