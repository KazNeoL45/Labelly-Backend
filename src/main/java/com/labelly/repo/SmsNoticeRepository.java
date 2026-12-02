package com.labelly.repo;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.labelly.domain.SmsNotice;

public interface SmsNoticeRepository extends JpaRepository<SmsNotice, Long> {

    Optional<SmsNotice> findFirstByPhoneAndStatusAndCreatedAtAfterOrderByIdDesc(String phone, String status, Instant after);

    @Modifying
    @Query("delete from SmsNotice n where n.createdAt < :cutoff")
    int deleteExpired(@Param("cutoff") Instant cutoff);
}
