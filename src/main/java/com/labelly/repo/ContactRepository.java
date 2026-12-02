package com.labelly.repo;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.labelly.domain.Contact;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    Optional<Contact> findByNameKey(String nameKey);

    @Modifying
    @Query("delete from Contact c where c.lastUsedAt < :cutoff")
    int deleteExpired(@Param("cutoff") Instant cutoff);
}
