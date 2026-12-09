package com.ems.storage;

import com.ems.entity.EmployeePhoto;
import com.ems.repository.EmployeePhotoRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Explicit, repeatable copy of legacy PostgreSQL photo rows into the configured
 * object store. Source rows are never deleted; each object is read back and
 * byte-verified before the runner advances.
 */
@Component
@ConditionalOnProperty(prefix = "ems.storage", name = "provider", havingValue = "s3")
@ConditionalOnProperty(prefix = "ems.storage", name = "migrate-database-photos", havingValue = "true")
public class DatabasePhotoMigrationRunner implements ApplicationRunner {
    private final EmployeePhotoRepository legacyRepository;
    private final PhotoStorage targetStorage;

    public DatabasePhotoMigrationRunner(
            EmployeePhotoRepository legacyRepository,
            PhotoStorage targetStorage) {
        this.legacyRepository = legacyRepository;
        this.targetStorage = targetStorage;
    }

    @Override
    @Transactional(readOnly = true)
    public void run(ApplicationArguments args) {
        long migrated = 0;
        try (Stream<EmployeePhoto> photos = legacyRepository.streamAll()) {
            var iterator = photos.iterator();
            while (iterator.hasNext()) {
                EmployeePhoto photo = iterator.next();
                byte[] source = photo.getData();
                targetStorage.store(photo.getEmployeeId(), photo.getContentType(), source);
                Optional<PhotoStorage.StoredPhoto> copied =
                        targetStorage.find(photo.getEmployeeId());
                if (copied.isEmpty()
                        || !photo.getContentType().equals(copied.get().contentType())
                        || !Arrays.equals(source, copied.get().data())) {
                    throw new IllegalStateException(
                            "Object-storage migration verification failed; source data was retained.");
                }
                migrated++;
            }
        }
        // Count only; never log employee identifiers or image data.
        System.getLogger(getClass().getName()).log(
                System.Logger.Level.INFO,
                "Verified {0} employee photo objects in private object storage.", migrated);
    }
}
