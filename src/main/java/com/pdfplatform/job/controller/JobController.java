package com.pdfplatform.job.controller;

import com.pdfplatform.file.entity.StoredFile;
import com.pdfplatform.file.service.FileService;
import com.pdfplatform.job.dto.CreateJobRequest;
import com.pdfplatform.job.dto.JobResponse;
import com.pdfplatform.job.service.JobService;
import com.pdfplatform.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobService jobService;
    private final FileService fileService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public JobResponse create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateJobRequest request) {
        return jobService.createJob(SecurityUtils.currentUserId(), idempotencyKey, request);
    }

    @GetMapping
    public List<JobResponse> list() {
        return jobService.listJobs(SecurityUtils.currentUserId());
    }

    @GetMapping("/{jobId}")
    public JobResponse get(@PathVariable UUID jobId) {
        return jobService.getJob(SecurityUtils.currentUserId(), jobId);
    }

    @GetMapping("/{jobId}/download")
    public ResponseEntity<Resource> downloadResult(@PathVariable UUID jobId) {
        UUID userId = SecurityUtils.currentUserId();
        StoredFile result = jobService.getResultFile(userId, jobId);
        Resource resource = fileService.loadAsResource(userId, result.getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + result.getOriginalName() + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(resource);
    }
}
