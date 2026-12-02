package com.labelly.web;

import com.labelly.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class Dtos {

    private Dtos() {
    }

    public record LoginRequest(
            @NotBlank @Size(max = 64) String username,
            @NotBlank @Size(max = 200) String password) {
    }

    public record LoginResponse(String token, long expiresInSeconds, String username, Role role) {
    }

    public record MeResponse(String username, Role role) {
    }

    public record ScanResponse(
            String name,
            String phone,
            Integer nameHeight,
            boolean lowQuality,
            boolean contactFound,
            String phoneMasked,
            String smsStatus,
            Boolean smsOk,
            Long noticeId) {
    }

    public record LookupResponse(boolean found, String name, String phone) {
    }

    public record CreateRecordRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 30) String phone,
            @NotBlank @Size(max = 700_000) String signature,
            Long noticeId) {
    }

    public record CreateRecordResponse(long id, boolean smsOk, String sms, String phoneMasked) {
    }

    public record ResendResponse(boolean smsOk, String sms) {
    }

    public record RecordView(
            long id,
            Instant createdAt,
            String name,
            String phoneMasked,
            String smsStatus,
            String createdBy,
            int daysLeft) {
    }

    public record PageView<T>(List<T> items, long total, int page, int size) {
    }

    public record ContactView(long id, String name, String phoneMasked, Instant lastUsedAt, int daysLeft) {
    }

    public record CreateContactRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 30) String phone) {
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 64) String username,
            @NotBlank @Size(min = 10, max = 100) String password,
            @NotNull Role role) {
    }

    public record EnabledRequest(boolean enabled) {
    }

    public record UserView(long id, String username, Role role, boolean enabled) {
    }
}
