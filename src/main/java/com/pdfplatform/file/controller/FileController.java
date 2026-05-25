package com.pdfplatform.file.controller;

import com.pdfplatform.file.dto.FileMetadataResponse;
import com.pdfplatform.file.service.FileService;
import com.pdfplatform.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public List<FileMetadataResponse> upload(@RequestParam("files") List<MultipartFile> files) {
        UUID userId = SecurityUtils.currentUserId();
        return fileService.uploadFiles(userId, files);
    }

    @GetMapping
    public List<FileMetadataResponse> list() {
        return fileService.listFiles(SecurityUtils.currentUserId());
    }

    @GetMapping("/{fileId}")
    public FileMetadataResponse metadata(@PathVariable UUID fileId) {
        return fileService.getMetadata(SecurityUtils.currentUserId(), fileId);
    }

    @GetMapping("/{fileId}/download")
    public ResponseEntity<Resource> download(@PathVariable UUID fileId) {
        UUID userId = SecurityUtils.currentUserId();
        Resource resource = fileService.loadAsResource(userId, fileId);
        var meta = fileService.getMetadata(userId, fileId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + meta.originalName() + "\"")
                .contentType(MediaType.parseMediaType(meta.contentType()))
                .body(resource);
    }
}
