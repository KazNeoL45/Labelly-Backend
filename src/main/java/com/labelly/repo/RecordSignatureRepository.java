package com.labelly.repo;

import org.springframework.data.jpa.repository.JpaRepository;

import com.labelly.domain.RecordSignature;

public interface RecordSignatureRepository extends JpaRepository<RecordSignature, Long> {
}
