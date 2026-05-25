package com.pdfplatform.job.repository;

import com.pdfplatform.job.entity.ProcessingJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProcessingJobRepository extends JpaRepository<ProcessingJob, UUID> {

    Optional<ProcessingJob> findByIdAndUserId(UUID id, UUID userId);

    Optional<ProcessingJob> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    List<ProcessingJob> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
