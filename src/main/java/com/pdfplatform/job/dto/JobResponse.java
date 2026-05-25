package com.pdfplatform.job.dto;

import com.pdfplatform.common.JobStatus;
import com.pdfplatform.common.JobType;
import com.pdfplatform.job.entity.ProcessingJob;

import java.time.Instant;
import java.util.UUID;

public record JobResponse(
        UUID id,
        JobType type,
        JobStatus status,
        UUID resultFileId,
        String errorMessage,
        int retryCount,
        Instant createdAt,
        Instant updatedAt
) {
    public static JobResponse from(ProcessingJob job) {
        return new JobResponse(
                job.getId(),
                job.getType(),
                job.getStatus(),
                job.getResultFile() != null ? job.getResultFile().getId() : null,
                job.getErrorMessage(),
                job.getRetryCount(),
                job.getCreatedAt(),
                job.getUpdatedAt()
        );
    }
}
