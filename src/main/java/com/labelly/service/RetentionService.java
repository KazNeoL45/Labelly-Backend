package com.labelly.service;

import com.labelly.config.AppProperties;
import com.labelly.repo.ContactRepository;
import com.labelly.repo.DeliveryRecordRepository;
import com.labelly.repo.SmsNoticeRepository;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RetentionService {

    private static final Logger log = LoggerFactory.getLogger(RetentionService.class);

    private final DeliveryRecordRepository records;
    private final SmsNoticeRepository notices;
    private final ContactRepository contacts;
    private final AppProperties props;

    public RetentionService(
            DeliveryRecordRepository records,
            SmsNoticeRepository notices,
            ContactRepository contacts,
            AppProperties props) {
        this.records = records;
        this.notices = notices;
        this.contacts = contacts;
        this.props = props;
    }

    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT1H")
    @Transactional
    public void purge() {
        Instant now = Instant.now();
        Instant recordCutoff = now.minus(Duration.ofDays(props.retention().recordDays()));
        Instant contactCutoff = now.minus(Duration.ofDays(props.retention().contactDays()));
        int deletedRecords = records.deleteExpired(recordCutoff);
        int deletedNotices = notices.deleteExpired(recordCutoff);
        int deletedContacts = contacts.deleteExpired(contactCutoff);
        if (deletedRecords + deletedNotices + deletedContacts > 0) {
            log.info("Retention purge removed {} records, {} notices, {} contacts",
                    deletedRecords, deletedNotices, deletedContacts);
        }
    }
}
