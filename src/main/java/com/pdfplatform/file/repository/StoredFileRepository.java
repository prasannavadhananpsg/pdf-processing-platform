package com.pdfplatform.file.repository;

import com.pdfplatform.file.entity.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StoredFileRepository extends JpaRepository<StoredFile, UUID> {

    Optional<StoredFile> findByIdAndUserId(UUID id, UUID userId);

    List<StoredFile> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
