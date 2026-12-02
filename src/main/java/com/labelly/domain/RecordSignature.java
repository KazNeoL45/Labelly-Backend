package com.labelly.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "record_signature")
public class RecordSignature {

    @Id
    @Column(name = "record_id")
    private Long recordId;

    @Column(nullable = false)
    private byte[] png;

    protected RecordSignature() {
    }

    public RecordSignature(Long recordId, byte[] png) {
        this.recordId = recordId;
        this.png = png;
    }

    public Long getRecordId() {
        return recordId;
    }

    public byte[] getPng() {
        return png;
    }
}
