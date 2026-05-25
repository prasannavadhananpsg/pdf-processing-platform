package com.pdfplatform.job.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pdfplatform.common.JobStatus;
import com.pdfplatform.common.JobType;
import com.pdfplatform.exception.ApiException;
import com.pdfplatform.file.entity.StoredFile;
import com.pdfplatform.file.service.FileService;
import com.pdfplatform.job.cache.JobStatusCacheService;
import com.pdfplatform.job.dto.CreateJobRequest;
import com.pdfplatform.job.dto.JobResponse;
import com.pdfplatform.job.entity.ProcessingJob;
import com.pdfplatform.job.repository.ProcessingJobRepository;
import com.pdfplatform.user.entity.User;
import com.pdfplatform.user.service.UserService;
import com.pdfplatform.worker.JobProcessingWorker;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobService {

    private final ProcessingJobRepository jobRepository;
    private final FileService fileService;
    private final UserService userService;
    private final JobProcessingWorker jobProcessingWorker;
    private final JobStatusCacheService jobStatusCache;
    private final ObjectMapper objectMapper;

    @Transactional
    public JobResponse createJob(UUID userId, String idempotencyKey, CreateJobRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Idempotency-Key header is required");
        }
        String key = idempotencyKey.trim();
        var existing = jobRepository.findByUserIdAndIdempotencyKey(userId, key);
        if (existing.isPresent()) {
            return toCachedResponse(userId, existing.get());
        }

        validateJobRequest(request);
        User user = userService.requireUser(userId);
        for (UUID fileId : request.inputFileIds()) {
            fileService.requireOwnedFile(userId, fileId);
        }

        ProcessingJob job = ProcessingJob.builder()
                .user(user)
                .type(request.type())
                .status(JobStatus.PENDING)
                .inputFileIds(request.inputFileIds().stream().map(UUID::toString).collect(Collectors.joining(",")))
                .parameters(serializeParams(request.parameters()))
                .idempotencyKey(key)
                .retryCount(0)
                .build();

        try {
            job = jobRepository.save(job);
        } catch (Exception e) {
            var dup = jobRepository.findByUserIdAndIdempotencyKey(userId, key);
            if (dup.isPresent()) {
                return toCachedResponse(userId, dup.get());
            }
            throw e;
        }

        JobResponse response = JobResponse.from(job);
        jobStatusCache.put(userId, job.getId(), response);
        jobProcessingWorker.processAsync(job.getId());
        return response;
    }

    @Transactional(readOnly = true)
    public JobResponse getJob(UUID userId, UUID jobId) {
        JobResponse cached = jobStatusCache.getIfPresent(userId, jobId);
        if (cached != null) {
            return cached;
        }
        ProcessingJob job = jobRepository.findByIdAndUserId(jobId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job not found"));
        JobResponse response = JobResponse.from(job);
        jobStatusCache.put(userId, jobId, response);
        return response;
    }

    @Transactional(readOnly = true)
    public List<JobResponse> listJobs(UUID userId) {
        return jobRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(JobResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public StoredFile getResultFile(UUID userId, UUID jobId) {
        ProcessingJob job = jobRepository.findByIdAndUserId(jobId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job not found"));
        if (job.getStatus() != JobStatus.COMPLETED || job.getResultFile() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Job result not ready");
        }
        return job.getResultFile();
    }

    public void updateStatus(ProcessingJob job, JobStatus status, String errorMessage) {
        job.setStatus(status);
        job.setErrorMessage(errorMessage);
        jobRepository.save(job);
        jobStatusCache.put(job.getUser().getId(), job.getId(), JobResponse.from(job));
    }

    public void completeJob(ProcessingJob job, StoredFile resultFile) {
        job.setStatus(JobStatus.COMPLETED);
        job.setResultFile(resultFile);
        job.setErrorMessage(null);
        jobRepository.save(job);
        jobStatusCache.put(job.getUser().getId(), job.getId(), JobResponse.from(job));
    }

    public ProcessingJob requireJob(UUID jobId) {
        return jobRepository.findById(jobId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Job not found"));
    }

    private JobResponse toCachedResponse(UUID userId, ProcessingJob job) {
        JobResponse response = JobResponse.from(job);
        jobStatusCache.put(userId, job.getId(), response);
        return response;
    }

    private void validateJobRequest(CreateJobRequest request) {
        JobType type = request.type();
        int count = request.inputFileIds().size();
        switch (type) {
            case MERGE -> {
                if (count < 2) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Merge requires at least 2 PDF files");
                }
            }
            case SPLIT, COMPRESS -> {
                if (count != 1) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, type + " requires exactly 1 PDF file");
                }
            }
            case IMAGE_TO_PDF -> {
                if (count < 1) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Image to PDF requires at least 1 image");
                }
            }
        }
    }

    private String serializeParams(java.util.Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(params);
        } catch (JsonProcessingException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid parameters");
        }
    }
}
