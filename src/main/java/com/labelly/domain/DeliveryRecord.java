package com.labelly.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "delivery_record")
public class DeliveryRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 10)
    private String phone;

    @Column(name = "sms_status", nullable = false, length = 200)
    private String smsStatus = "pending";

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    protected DeliveryRecord() {
    }

    public DeliveryRecord(String name, String phone, String createdBy) {
        this.name = name;
        this.phone = phone;
        this.createdBy = createdBy;
    }

    public Long getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getSmsStatus() {
        return smsStatus;
    }

    public void setSmsStatus(String smsStatus) {
        this.smsStatus = smsStatus;
    }

    public String getCreatedBy() {
        return createdBy;
    }
}
