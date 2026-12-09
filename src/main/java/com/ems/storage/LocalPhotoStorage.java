package com.ems.storage;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Persistent local-disk adapter for development and single-host installations.
 * The configured directory must be mounted on a durable volume in hosted use.
 */
@Component
@ConditionalOnProperty(prefix = "ems.storage", name = "provider", havingValue = "local")
public class LocalPhotoStorage implements PhotoStorage {
    private final Path root;

    public LocalPhotoStorage(@Value("${ems.storage.local.directory:./var/ems-storage}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
    }

    @Override
    public void store(Long employeeId, String contentType, byte[] data) {
        Path object = objectPath(employeeId);
        Path type = contentTypePath(employeeId);
        try {
            Files.createDirectories(object.getParent());
            atomicWrite(object, data);
            atomicWrite(type, contentType.getBytes(StandardCharsets.US_ASCII));
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to persist employee photo.", exception);
        }
    }

    @Override
    public Optional<StoredPhoto> find(Long employeeId) {
        Path object = objectPath(employeeId);
        Path type = contentTypePath(employeeId);
        if (!Files.isRegularFile(object) || !Files.isRegularFile(type)) {
            return Optional.empty();
        }
        try {
            String contentType = Files.readString(type, StandardCharsets.US_ASCII);
            if (!contentType.equals("image/jpeg")
                    && !contentType.equals("image/png")
                    && !contentType.equals("image/webp")) {
                throw new IllegalStateException("Stored employee photo has an invalid content type.");
            }
            return Optional.of(new StoredPhoto(contentType, Files.readAllBytes(object)));
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read employee photo.", exception);
        }
    }

    private Path objectPath(Long employeeId) {
        return safePath(employeeId, ".image");
    }

    private Path contentTypePath(Long employeeId) {
        return safePath(employeeId, ".type");
    }

    private Path safePath(Long employeeId, String suffix) {
        if (employeeId == null || employeeId <= 0) {
            throw new IllegalArgumentException("Employee id must be positive.");
        }
        Path path = root.resolve("employee-photos").resolve(employeeId + suffix).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid employee photo key.");
        }
        return path;
    }

    private static void atomicWrite(Path target, byte[] bytes) throws IOException {
        Path temporary = Files.createTempFile(target.getParent(), ".photo-", ".tmp");
        try {
            Files.write(temporary, bytes);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
