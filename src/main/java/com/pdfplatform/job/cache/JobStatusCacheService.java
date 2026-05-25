package com.pdfplatform.job.cache;

import com.pdfplatform.config.CacheConfig;
import com.pdfplatform.job.dto.JobResponse;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class JobStatusCacheService {

    private final Cache cache;

    public JobStatusCacheService(CacheManager cacheManager) {
        this.cache = cacheManager.getCache(CacheConfig.JOB_STATUS_CACHE);
    }

    public JobResponse getIfPresent(UUID userId, UUID jobId) {
        if (cache == null) {
            return null;
        }
        Cache.ValueWrapper wrapper = cache.get(key(userId, jobId));
        return wrapper != null ? (JobResponse) wrapper.get() : null;
    }

    public void put(UUID userId, UUID jobId, JobResponse response) {
        if (cache != null) {
            cache.put(key(userId, jobId), response);
        }
    }

    public void evict(UUID userId, UUID jobId) {
        if (cache != null) {
            cache.evict(key(userId, jobId));
        }
    }

    private String key(UUID userId, UUID jobId) {
        return userId + ":" + jobId;
    }
}
