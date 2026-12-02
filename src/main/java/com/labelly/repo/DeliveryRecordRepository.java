package com.labelly.repo;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.labelly.domain.DeliveryRecord;

public interface DeliveryRecordRepository extends JpaRepository<DeliveryRecord, Long> {

    Page<DeliveryRecord> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Modifying
    @Query("delete from DeliveryRecord r where r.createdAt < :cutoff")
    int deleteExpired(@Param("cutoff") Instant cutoff);
}
