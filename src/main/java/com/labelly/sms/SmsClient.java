package com.labelly.sms;

import com.labelly.config.AppProperties;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class SmsClient {

    public record Result(boolean ok, String status) {
    }

    private record Raw(int status, String body) {
    }

    private static final Logger log = LoggerFactory.getLogger(SmsClient.class);
    private static final Pattern SUCCESS = Pattern.compile("\"success\"\\s*:\\s*true");
    private static final Pattern MESSAGE = Pattern.compile("\"message\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private final AppProperties.Sms sms;
    private final RestClient client;

    public SmsClient(AppProperties props) {
        this.sms = props.sms();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.client = RestClient.builder().baseUrl(sms.baseUrl()).requestFactory(factory).build();
    }

    public String okStatus() {
        return sms.sandbox() ? "sandbox" : "sent";
    }

    public Result send(String phone, String message) {
        if (sms.apiKey() == null || sms.apiKey().isBlank()) {
            return new Result(false, "failed: SMS_API_KEY is not set");
        }
        StringBuilder json = new StringBuilder("{");
        json.append("\"message\":").append(quote(message));
        json.append(",\"numbers\":").append(quote(phone));
        json.append(",\"country_code\":\"52\"");
        if (sms.sandbox()) {
            json.append(",\"sandbox\":\"1\"");
        }
        if (sms.sender() != null && !sms.sender().isBlank()) {
            json.append(",\"sender\":").append(quote(sms.sender()));
        }
        json.append("}");

        Raw raw;
        try {
            raw = client.post()
                    .uri("/sms/send")
                    .header("apikey", sms.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json.toString())
                    .exchange((request, response) -> new Raw(
                            response.getStatusCode().value(),
                            new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8)));
        } catch (RuntimeException e) {
            log.warn("SMS request failed: {}", e.getMessage());
            return new Result(false, "failed: " + shorten(e.getMessage()));
        }

        if (raw.status() >= 200 && raw.status() < 300 && SUCCESS.matcher(raw.body()).find()) {
            return new Result(true, okStatus());
        }
        Matcher matcher = MESSAGE.matcher(raw.body());
        String reason = matcher.find() ? matcher.group(1) : "HTTP " + raw.status();
        log.warn("SMS rejected: HTTP {} {}", raw.status(), shorten(raw.body()));
        return new Result(false, "failed: " + shorten(reason));
    }

    private static String quote(String value) {
        StringBuilder builder = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> {
                    if (c < 0x20) {
                        builder.append(String.format("\\u%04x", (int) c));
                    } else {
                        builder.append(c);
                    }
                }
            }
        }
        return builder.append('"').toString();
    }

    private static String shorten(String text) {
        if (text == null) {
            return "unknown error";
        }
        String flat = text.replaceAll("\\s+", " ").trim();
        return flat.length() > 120 ? flat.substring(0, 120) : flat;
    }
}
