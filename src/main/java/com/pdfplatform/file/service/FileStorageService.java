package com.pdfplatform.file.service;

import com.pdfplatform.config.AppProperties;
import com.pdfplatform.exception.ApiException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileStorageService {

    private final AppProperties appProperties;
    private Path basePath;

    @PostConstruct
    void init() throws IOException {
        basePath = Path.of(appProperties.getStorage().getBasePath()).toAbsolutePath().normalize();
        Files.createDirectories(basePath);
    }

    public Path resolveStoredPath(String relativePath) {
        Path resolved = basePath.resolve(relativePath).normalize();
        if (!resolved.startsWith(basePath)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Invalid file path");
        }
        return resolved;
    }

    public String store(UUID userId, String originalName, InputStream content) throws IOException {
        String safeName = sanitize(originalName);
        String relative = userId + "/" + UUID.randomUUID() + "_" + safeName;
        Path target = resolveStoredPath(relative);
        Files.createDirectories(target.getParent());
        Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
        return relative;
    }

    private String sanitize(String name) {
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
