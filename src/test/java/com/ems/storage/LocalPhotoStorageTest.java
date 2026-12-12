package com.ems.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalPhotoStorageTest {
    @TempDir
    Path directory;

    @Test
    void storesAndRetrievesPrivatePhotoBytesAndContentType() {
        LocalPhotoStorage storage = new LocalPhotoStorage(directory.toString());
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2};

        storage.store(42L, "image/jpeg", jpeg);

        var result = storage.find(42L);
        assertThat(result).isPresent();
        assertThat(result.orElseThrow().contentType()).isEqualTo("image/jpeg");
        assertThat(result.orElseThrow().data()).containsExactly(jpeg);
    }

    @Test
    void missingPhotoReturnsEmpty() {
        LocalPhotoStorage storage = new LocalPhotoStorage(directory.toString());

        assertThat(storage.find(99L)).isEmpty();
    }

    @Test
    void rejectsInvalidEmployeeIdentifiers() {
        LocalPhotoStorage storage = new LocalPhotoStorage(directory.toString());

        assertThatThrownBy(() -> storage.store(-1L, "image/jpeg", new byte[]{1}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.find(0L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
