package com.labelly.service;

import com.labelly.config.AppProperties;
import com.labelly.domain.Contact;
import com.labelly.ocr.LabelScanner;
import com.labelly.util.PhoneUtil;
import com.labelly.web.ApiException;
import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ScanService {

    public record Result(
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

    private static final Logger log = LoggerFactory.getLogger(ScanService.class);

    private final LabelScanner scanner;
    private final ContactService contacts;
    private final NoticeService notices;
    private final AppProperties props;
    private final Semaphore permits;

    public ScanService(LabelScanner scanner, ContactService contacts, NoticeService notices, AppProperties props) {
        this.scanner = scanner;
        this.contacts = contacts;
        this.notices = notices;
        this.props = props;
        this.permits = new Semaphore(Math.max(1, props.ocr().maxConcurrentScans()));
    }

    public Result scan(byte[] image) {
        LabelScanner.Outcome outcome = recognize(image);
        String name = outcome.name();
        boolean lowQuality = name == null
                || outcome.nameHeight() == null
                || outcome.nameHeight() < props.ocr().minNameHeight();
        log.info("Scan finished: nameFound={} attempts={} nameHeight={}",
                name != null, outcome.attempts(), outcome.nameHeight());

        if (name == null) {
            return new Result(null, null, null, true, false, null, null, null, null);
        }

        Optional<Contact> contact = contacts.find(name);
        if (contact.isEmpty()) {
            return new Result(name, outcome.phone(), outcome.nameHeight(), lowQuality, false, null, null, null, null);
        }
        Contact known = contact.get();
        contacts.touch(name);
        if (!props.sms().onScan()) {
            return new Result(name, null, outcome.nameHeight(), lowQuality, true,
                    PhoneUtil.mask(known.getPhone()), null, null, null);
        }
        NoticeService.Notice notice = notices.notifyRecipient(known.getName(), known.getPhone());
        return new Result(name, null, outcome.nameHeight(), lowQuality, true,
                PhoneUtil.mask(known.getPhone()), notice.status(), notice.ok(), notice.id());
    }

    private LabelScanner.Outcome recognize(byte[] image) {
        boolean acquired = false;
        try {
            acquired = permits.tryAcquire(15, TimeUnit.SECONDS);
            if (!acquired) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The scanner is busy. Try again in a moment.");
            }
            return scanner.scan(image);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The scan was interrupted.");
        } catch (IOException e) {
            log.error("OCR failed", e);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The text recognition engine is unavailable.");
        } finally {
            if (acquired) {
                permits.release();
            }
        }
    }
}
