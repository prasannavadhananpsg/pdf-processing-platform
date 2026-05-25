package com.pdfplatform.file.service;

import com.pdfplatform.exception.ApiException;
import com.pdfplatform.file.dto.FileMetadataResponse;
import com.pdfplatform.file.entity.StoredFile;
import com.pdfplatform.file.repository.StoredFileRepository;
import com.pdfplatform.user.entity.User;
import com.pdfplatform.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileService {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png",
            "image/gif",
            "image/webp"
    );

    private final StoredFileRepository fileRepository;
    private final FileStorageService storageService;
    private final UserService userService;

    @Transactional
    public List<FileMetadataResponse> uploadFiles(UUID userId, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No files provided");
        }
        User user = userService.requireUser(userId);
        List<FileMetadataResponse> results = new ArrayList<>();
        for (MultipartFile file : files) {
            results.add(uploadSingle(user, file));
        }
        return results;
    }

    private FileMetadataResponse uploadSingle(User user, MultipartFile file) {
        if (file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Empty file: " + file.getOriginalFilename());
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Unsupported file type: " + contentType + " for " + file.getOriginalFilename());
        }
        try {
            String storedPath = storageService.store(user.getId(), file.getOriginalFilename(), file.getInputStream());
            StoredFile entity = StoredFile.builder()
                    .user(user)
                    .originalName(file.getOriginalFilename())
                    .storedPath(storedPath)
                    .contentType(contentType)
                    .sizeBytes(file.getSize())
                    .build();
            return FileMetadataResponse.from(fileRepository.save(entity));
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store file");
        }
    }

    @Transactional(readOnly = true)
    public FileMetadataResponse getMetadata(UUID userId, UUID fileId) {
        StoredFile file = requireOwnedFile(userId, fileId);
        return FileMetadataResponse.from(file);
    }

    @Transactional(readOnly = true)
    public List<FileMetadataResponse> listFiles(UUID userId) {
        return fileRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(FileMetadataResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Resource loadAsResource(UUID userId, UUID fileId) {
        StoredFile file = requireOwnedFile(userId, fileId);
        try {
            var path = storageService.resolveStoredPath(file.getStoredPath());
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "File not found on disk");
            }
            return resource;
        } catch (MalformedURLException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Invalid stored path");
        }
    }

    @Transactional(readOnly = true)
    public StoredFile requireOwnedFile(UUID userId, UUID fileId) {
        return fileRepository.findByIdAndUserId(fileId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "File not found"));
    }

    @Transactional
    public StoredFile saveResultFile(User user, String originalName, String contentType,
                                     long sizeBytes, String storedPath) {
        StoredFile entity = StoredFile.builder()
                .user(user)
                .originalName(originalName)
                .storedPath(storedPath)
                .contentType(contentType)
                .sizeBytes(sizeBytes)
                .build();
        return fileRepository.save(entity);
    }
}
