package com.ems.storage;

import com.ems.entity.EmployeePhoto;
import com.ems.repository.EmployeePhotoRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/** Keeps the existing PostgreSQL-backed photo format as the safe default. */
@Component
@ConditionalOnProperty(prefix = "ems.storage", name = "provider", havingValue = "database", matchIfMissing = true)
@Transactional
public class DatabasePhotoStorage implements PhotoStorage {
    private final EmployeePhotoRepository repository;

    public DatabasePhotoStorage(EmployeePhotoRepository repository) {
        this.repository = repository;
    }

    @Override
    public void store(Long employeeId, String contentType, byte[] data) {
        repository.save(EmployeePhoto.builder()
                .employeeId(employeeId)
                .contentType(contentType)
                .data(data.clone())
                .updatedAt(LocalDateTime.now())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StoredPhoto> find(Long employeeId) {
        return repository.findById(employeeId)
                .map(photo -> new StoredPhoto(photo.getContentType(), photo.getData()));
    }
}
