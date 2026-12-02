package com.labelly.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Admin admin, Cors cors, Retention retention, Sms sms, Ocr ocr) {

    public record Jwt(String secret, Duration ttl) {
    }

    public record Admin(String username, String password) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Retention(int recordDays, int contactDays) {
    }

    public record Sms(
            String apiKey,
            String baseUrl,
            boolean sandbox,
            String sender,
            String template,
            boolean onScan,
            int cooldownMinutes) {
    }

    public record Ocr(
            String command,
            String languages,
            String tessdataPath,
            int timeoutSeconds,
            int maxImageSide,
            double minWordConfidence,
            int minNameHeight,
            int maxConcurrentScans) {
    }
}
