package com.labelly.service;

import com.labelly.domain.Contact;
import com.labelly.domain.DeliveryRecord;
import com.labelly.sms.SmsClient;
import com.labelly.util.NameUtil;
import com.labelly.util.PhoneUtil;
import com.labelly.util.SignatureUtil;
import com.labelly.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RecordService {

    public record Created(long id, boolean smsOk, String smsStatus, String phone) {
    }

    private static final int MAX_NAME_LENGTH = 120;

    private final RecordStore store;
    private final ContactService contacts;
    private final NoticeService notices;

    public RecordService(RecordStore store, ContactService contacts, NoticeService notices) {
        this.store = store;
        this.contacts = contacts;
        this.notices = notices;
    }

    public Created create(String rawName, String rawPhone, String signatureDataUrl, Long noticeId, String username) {
        String name = NameUtil.collapseSpaces(rawName);
        if (name.isEmpty() || NameUtil.key(name).isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "A valid name is required.");
        }

        String phone;
        if (rawPhone != null && !rawPhone.isBlank()) {
            phone = PhoneUtil.normalizeMx(rawPhone).orElseThrow(() -> new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY, "Invalid phone number. Use a 10-digit Mexican number."));
        } else {
            phone = contacts.find(name).map(Contact::getPhone).orElseThrow(() -> new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY, "Phone number is required for this name."));
        }

        byte[] signature;
        try {
            signature = SignatureUtil.decode(signatureDataUrl);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        }

        DeliveryRecord record = store.save(name, phone, signature, username);
        contacts.remember(name, phone);

        boolean smsOk;
        String status;
        if (notices.findUsable(noticeId, phone).isPresent()) {
            smsOk = true;
            status = notices.okStatus() + " (on scan)";
        } else {
            NoticeService.Notice notice = notices.notifyRecipient(name, phone);
            smsOk = notice.ok();
            status = notice.status();
        }
        store.updateSmsStatus(record.getId(), status);
        return new Created(record.getId(), smsOk, status, phone);
    }

    public SmsClient.Result resend(long id) {
        DeliveryRecord record = store.find(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Record not found."));
        SmsClient.Result result = notices.sendDirect(record.getName(), record.getPhone());
        store.updateSmsStatus(id, result.status());
        return result;
    }
}
