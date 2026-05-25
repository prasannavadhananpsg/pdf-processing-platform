package com.pdfplatform.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class CacheConfig {

    public static final String JOB_STATUS_CACHE = "jobStatus";

    @Bean
    public CacheManager cacheManager(AppProperties appProperties) {
        CaffeineCacheManager manager = new CaffeineCacheManager(JOB_STATUS_CACHE);
        manager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(appProperties.getCache().getJobStatusTtlSeconds(), TimeUnit.SECONDS)
                .maximumSize(10_000));
        return manager;
    }
}
