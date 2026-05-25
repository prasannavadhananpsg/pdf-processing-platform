package com.pdfplatform.job.dto;

import com.pdfplatform.common.JobType;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CreateJobRequest(
        @NotNull JobType type,
        @NotEmpty List<UUID> inputFileIds,
        Map<String, String> parameters
) {}
