package com.labelly.service;

import com.labelly.config.AppProperties;
import com.labelly.domain.SmsNotice;
import com.labelly.repo.SmsNoticeRepository;
import com.labelly.sms.SmsClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class NoticeService {

    public record Notice(boolean ok, String status, Long id) {
    }

    private final SmsClient sms;
    private final SmsNoticeRepository notices;
    private final AppProperties props;

    public NoticeService(SmsClient sms, SmsNoticeRepository notices, AppProperties props) {
        this.sms = sms;
        this.notices = notices;
        this.props = props;
    }

    public Notice notifyRecipient(String name, String phone) {
        int cooldown = props.sms().cooldownMinutes();
        if (cooldown > 0) {
            Instant since = Instant.now().minus(Duration.ofMinutes(cooldown));
            Optional<SmsNotice> recent = notices.findFirstByPhoneAndStatusAndCreatedAtAfterOrderByIdDesc(
                    phone, sms.okStatus(), since);
            if (recent.isPresent()) {
                return new Notice(true, recent.get().getStatus() + " (recent)", recent.get().getId());
            }
        }
        SmsClient.Result result = sms.send(phone, buildMessage(name));
        SmsNotice saved = notices.save(new SmsNotice(truncate(name, 120), phone, truncate(result.status(), 200)));
        return new Notice(result.ok(), result.status(), saved.getId());
    }

    public Optional<SmsNotice> findUsable(Long noticeId, String phone) {
        if (noticeId == null) {
            return Optional.empty();
        }
        return notices.findById(noticeId)
                .filter(n -> n.getPhone().equals(phone))
                .filter(n -> n.getStatus().equals(sms.okStatus()))
                .filter(n -> n.getCreatedAt().isAfter(Instant.now().minus(Duration.ofDays(1))));
    }

    public String buildMessage(String name) {
        String message = props.sms().template().replace("{name}", name);
        return message.length() > 1600 ? message.substring(0, 1600) : message;
    }

    public String okStatus() {
        return sms.okStatus();
    }

    public SmsClient.Result sendDirect(String name, String phone) {
        return sms.send(phone, buildMessage(name));
    }

    private static String truncate(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }
}
