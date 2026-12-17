package com.bprr.casemanagement.documents.infrastructure.storage;

import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.FileNotFoundException;
import java.io.InputStream;

/** Keeps files in an Amazon S3 bucket (AWS SDK v2). */
public class S3DocumentStorageService implements DocumentStorageService {

    private final S3Client s3;
    private final String bucket;

    public S3DocumentStorageService(S3Client s3, String bucket) {
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Override
    public String provider() {
        return "S3";
    }

    @Override
    public void store(String objectKey, InputStream content, long sizeBytes, String contentType) {
        s3.putObject(PutObjectRequest.builder().bucket(bucket).key(objectKey).contentType(contentType)
                .contentLength(sizeBytes).build(), RequestBody.fromInputStream(content, sizeBytes));
    }

    @Override
    public Resource load(String objectKey) throws FileNotFoundException {
        try {
            return new InputStreamResource(s3.getObject(GetObjectRequest.builder().bucket(bucket).key(objectKey).build()));
        } catch (NoSuchKeyException ex) {
            throw new FileNotFoundException(objectKey);
        }
    }

    @Override
    public void delete(String objectKey) {
        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(objectKey).build());
    }
}
