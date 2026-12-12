package com.ems.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.util.Optional;

/** S3-compatible private object storage. No public object URL is ever returned. */
@Component
@ConditionalOnProperty(prefix = "ems.storage", name = "provider", havingValue = "s3")
public class S3PhotoStorage implements PhotoStorage {
    private final S3Client client;
    private final String bucket;

    public S3PhotoStorage(S3Client client, @Value("${ems.storage.s3.bucket}") String bucket) {
        this.client = client;
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalStateException("EMS_STORAGE_S3_BUCKET is required when S3 storage is selected.");
        }
        this.bucket = bucket;
    }

    @Override
    public void store(Long employeeId, String contentType, byte[] data) {
        String key = objectKey(employeeId);
        client.putObject(PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(contentType)
                        .build(),
                RequestBody.fromBytes(data));
    }

    @Override
    public Optional<StoredPhoto> find(Long employeeId) {
        try {
            ResponseBytes<GetObjectResponse> response = client.getObjectAsBytes(
                    GetObjectRequest.builder().bucket(bucket).key(objectKey(employeeId)).build());
            String contentType = response.response().contentType();
            if (contentType == null || !(contentType.equals("image/jpeg")
                    || contentType.equals("image/png") || contentType.equals("image/webp"))) {
                throw new IllegalStateException("Stored employee photo has an invalid content type.");
            }
            return Optional.of(new StoredPhoto(contentType, response.asByteArray()));
        } catch (NoSuchKeyException exception) {
            return Optional.empty();
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) {
                return Optional.empty();
            }
            throw new IllegalStateException("Unable to retrieve employee photo from object storage.", exception);
        }
    }

    private static String objectKey(Long employeeId) {
        if (employeeId == null || employeeId <= 0) {
            throw new IllegalArgumentException("Employee id must be positive.");
        }
        return "employee-photos/" + employeeId + ".image";
    }
}
