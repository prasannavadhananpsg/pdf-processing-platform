package com.pdfplatform.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Storage storage = new Storage();
    private Job job = new Job();
    private Cache cache = new Cache();

    @Getter
    @Setter
    public static class Jwt {
        private String secret;
        private long expirationMs;
    }

    @Getter
    @Setter
    public static class Storage {
        private String basePath;
    }

    @Getter
    @Setter
    public static class Job {
        private int maxRetries;
    }

    @Getter
    @Setter
    public static class Cache {
        private long jobStatusTtlSeconds;
    }
}
