package com.ems.storage;

import java.util.Optional;

/**
 * Private employee-photo storage boundary. Implementations must never expose
 * employee documents through public URLs.
 */
public interface PhotoStorage {
    void store(Long employeeId, String contentType, byte[] data);

    Optional<StoredPhoto> find(Long employeeId);

    record StoredPhoto(String contentType, byte[] data) {
    }
}
