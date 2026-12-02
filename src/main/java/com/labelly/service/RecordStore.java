package com.labelly.service;

import com.labelly.domain.DeliveryRecord;
import com.labelly.domain.RecordSignature;
import com.labelly.repo.DeliveryRecordRepository;
import com.labelly.repo.RecordSignatureRepository;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecordStore {

    private final DeliveryRecordRepository records;
    private final RecordSignatureRepository signatures;

    public RecordStore(DeliveryRecordRepository records, RecordSignatureRepository signatures) {
        this.records = records;
        this.signatures = signatures;
    }

    @Transactional
    public DeliveryRecord save(String name, String phone, byte[] signature, String createdBy) {
        DeliveryRecord record = records.save(new DeliveryRecord(name, phone, createdBy));
        signatures.save(new RecordSignature(record.getId(), signature));
        return record;
    }

    @Transactional
    public void updateSmsStatus(long id, String status) {
        records.findById(id).ifPresent(record ->
                record.setSmsStatus(status.length() > 200 ? status.substring(0, 200) : status));
    }

    @Transactional(readOnly = true)
    public Page<DeliveryRecord> page(Pageable pageable) {
        return records.findAllByOrderByCreatedAtDesc(pageable);
    }

    @Transactional(readOnly = true)
    public Optional<DeliveryRecord> find(long id) {
        return records.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<byte[]> signature(long id) {
        return signatures.findById(id).map(RecordSignature::getPng);
    }

    @Transactional
    public void delete(long id) {
        records.deleteById(id);
    }
}
