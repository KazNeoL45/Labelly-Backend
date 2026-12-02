package com.labelly.web;

import com.labelly.config.AppProperties;
import com.labelly.domain.DeliveryRecord;
import com.labelly.service.RecordService;
import com.labelly.service.RecordStore;
import com.labelly.sms.SmsClient;
import com.labelly.util.PhoneUtil;
import com.labelly.web.Dtos.CreateRecordRequest;
import com.labelly.web.Dtos.CreateRecordResponse;
import com.labelly.web.Dtos.PageView;
import com.labelly.web.Dtos.RecordView;
import com.labelly.web.Dtos.ResendResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/records")
public class RecordController {

    private static final int MAX_PAGE_SIZE = 100;

    private final RecordService service;
    private final RecordStore store;
    private final AppProperties props;

    public RecordController(RecordService service, RecordStore store, AppProperties props) {
        this.service = service;
        this.store = store;
        this.props = props;
    }

    @PostMapping
    public CreateRecordResponse create(@Valid @RequestBody CreateRecordRequest request, Authentication authentication) {
        RecordService.Created created = service.create(
                request.name(),
                request.phone(),
                request.signature(),
                request.noticeId(),
                authentication.getName());
        return new CreateRecordResponse(
                created.id(),
                created.smsOk(),
                created.smsStatus(),
                PhoneUtil.mask(created.phone()));
    }

    @GetMapping
    public PageView<RecordView> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        Page<DeliveryRecord> result = store.page(PageRequest.of(safePage, safeSize));
        return new PageView<>(
                result.getContent().stream().map(this::toView).toList(),
                result.getTotalElements(),
                safePage,
                safeSize);
    }

    @GetMapping(value = "/{id}/signature", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> signature(@PathVariable long id) {
        byte[] png = store.signature(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Signature not found."));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, Authentication authentication) {
        DeliveryRecord record = store.find(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Record not found."));
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!admin && !record.getCreatedBy().equalsIgnoreCase(authentication.getName())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only delete your own records.");
        }
        store.delete(id);
    }

    @PostMapping("/{id}/sms")
    public ResendResponse resend(@PathVariable long id) {
        SmsClient.Result result = service.resend(id);
        return new ResendResponse(result.ok(), result.status());
    }

    private RecordView toView(DeliveryRecord record) {
        Instant expiry = record.getCreatedAt().plus(Duration.ofDays(props.retention().recordDays()));
        return new RecordView(
                record.getId(),
                record.getCreatedAt(),
                record.getName(),
                PhoneUtil.mask(record.getPhone()),
                record.getSmsStatus(),
                record.getCreatedBy(),
                ContactController.daysLeft(expiry));
    }
}
