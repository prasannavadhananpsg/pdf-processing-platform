package com.pdfplatform.worker;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pdfplatform.common.JobStatus;
import com.pdfplatform.common.JobType;
import com.pdfplatform.config.AppProperties;
import com.pdfplatform.file.entity.StoredFile;
import com.pdfplatform.file.service.FileStorageService;
import com.pdfplatform.file.service.FileService;
import com.pdfplatform.job.entity.ProcessingJob;
import com.pdfplatform.job.repository.ProcessingJobRepository;
import com.pdfplatform.job.service.JobService;
import com.pdfplatform.notification.NotificationService;
import com.pdfplatform.worker.pdf.PdfOperationExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class JobProcessingWorker {

    private final ProcessingJobRepository jobRepository;
    private final JobService jobService;
    private final FileService fileService;
    private final FileStorageService fileStorageService;
    private final PdfOperationExecutor pdfOperationExecutor;
    private final NotificationService notificationService;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;

    public JobProcessingWorker(
            ProcessingJobRepository jobRepository,
            @Lazy JobService jobService,
            FileService fileService,
            FileStorageService fileStorageService,
            PdfOperationExecutor pdfOperationExecutor,
            NotificationService notificationService,
            AppProperties appProperties,
            ObjectMapper objectMapper) {
        this.jobRepository = jobRepository;
        this.jobService = jobService;
        this.fileService = fileService;
        this.fileStorageService = fileStorageService;
        this.pdfOperationExecutor = pdfOperationExecutor;
        this.notificationService = notificationService;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Async("jobExecutor")
    public void processAsync(UUID jobId) {
        ProcessingJob job = jobRepository.findById(jobId).orElse(null);
        if (job == null) {
            return;
        }
        processWithRetry(job);
    }

    private void processWithRetry(ProcessingJob job) {
        int maxRetries = appProperties.getJob().getMaxRetries();
        while (job.getRetryCount() <= maxRetries) {
            try {
                runJob(job);
                return;
            } catch (Exception e) {
                log.warn("Job {} failed (attempt {}): {}", job.getId(), job.getRetryCount() + 1, e.getMessage());
                job.setRetryCount(job.getRetryCount() + 1);
                if (job.getRetryCount() > maxRetries) {
                    failJob(job, e.getMessage());
                    return;
                }
                jobRepository.save(job);
            }
        }
    }

    void runJob(ProcessingJob job) throws IOException {
        jobService.updateStatus(job, JobStatus.PROCESSING, null);
        job = jobRepository.findById(job.getId()).orElseThrow();

        Map<String, String> params = parseParams(job.getParameters());
        UUID userId = job.getUser().getId();

        List<Path> inputs = pdfOperationExecutor.resolveInputPaths(
                job.getInputFileIds(),
                fileId -> {
                    StoredFile f = fileService.requireOwnedFile(userId, fileId);
                    return fileStorageService.resolveStoredPath(f.getStoredPath());
                });

        byte[] result = pdfOperationExecutor.execute(job.getType(), inputs, params);
        String resultName = outputFileName(job.getType());
        Path temp = Files.createTempFile("job-result-", ".pdf");
        try {
            Files.write(temp, result);
            String storedPath = fileStorageService.store(userId, resultName, Files.newInputStream(temp));
            StoredFile resultFile = fileService.saveResultFile(
                    job.getUser(),
                    resultName,
                    "application/pdf",
                    result.length,
                    storedPath);
            job = jobRepository.findById(job.getId()).orElseThrow();
            jobService.completeJob(job, resultFile);
            notificationService.notifyJobCompleted(job);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void failJob(ProcessingJob job, String message) {
        job = jobRepository.findById(job.getId()).orElse(job);
        jobService.updateStatus(job, JobStatus.FAILED, message);
        notificationService.notifyJobFailed(job, message);
    }

    private Map<String, String> parseParams(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String outputFileName(JobType type) {
        return switch (type) {
            case MERGE -> "merged.pdf";
            case SPLIT -> "split.pdf";
            case COMPRESS -> "compressed.pdf";
            case IMAGE_TO_PDF -> "from-images.pdf";
        };
    }
}
