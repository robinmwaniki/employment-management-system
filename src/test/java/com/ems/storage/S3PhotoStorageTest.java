package com.ems.storage;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class S3PhotoStorageTest {
    @Test
    void writesAndReadsObjectsThroughPrivateBucketApi() {
        S3Client client = mock(S3Client.class);
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2};
        when(client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(
                        GetObjectResponse.builder().contentType("image/jpeg").build(), jpeg));
        S3PhotoStorage storage = new S3PhotoStorage(client, "private-ems");

        storage.store(7L, "image/jpeg", jpeg);
        var result = storage.find(7L);

        verify(client).putObject(any(PutObjectRequest.class), any(software.amazon.awssdk.core.sync.RequestBody.class));
        assertThat(result).isPresent();
        assertThat(result.orElseThrow().contentType()).isEqualTo("image/jpeg");
        assertThat(result.orElseThrow().data()).containsExactly(jpeg);
    }
    @Test
    void returnsEmptyWhenObjectIsMissing() {
        S3Client client = mock(S3Client.class);
        when(client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(404).build());
        S3PhotoStorage storage = new S3PhotoStorage(client, "private-ems");
        assertThat(storage.find(7L)).isEmpty();
    }

    @Test
    void reportsObjectStoreFailuresWithoutTreatingThemAsMissingFiles() {
        S3Client client = mock(S3Client.class);
        when(client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(503).build());
        S3PhotoStorage storage = new S3PhotoStorage(client, "private-ems");
        assertThatThrownBy(() -> storage.find(7L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unable to retrieve employee photo");
    }
}
