package com.pdfplatform.notification;

import com.pdfplatform.job.entity.ProcessingJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class NotificationService {

    public void notifyJobCompleted(ProcessingJob job) {
        log.info("[NOTIFICATION] Job COMPLETED | jobId={} | userId={} | type={} | resultFileId={}",
                job.getId(),
                job.getUser().getId(),
                job.getType(),
                job.getResultFile() != null ? job.getResultFile().getId() : "none");
    }

    public void notifyJobFailed(ProcessingJob job, String reason) {
        log.warn("[NOTIFICATION] Job FAILED | jobId={} | userId={} | type={} | reason={}",
                job.getId(),
                job.getUser().getId(),
                job.getType(),
                reason);
    }
}
