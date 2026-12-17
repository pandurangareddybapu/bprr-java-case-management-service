package com.bprr.casemanagement.documents.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;

/**
 * {@code app.storage.*}: where document files are kept.
 *
 * @param provider  {@code local} (default), {@code s3} or {@code minio}
 * @param localRoot folder for the local provider
 * @param s3        settings for {@code s3} and {@code minio}
 */
@ConfigurationProperties("app.storage")
public record StorageProperties(
        @DefaultValue("local") String provider,
        @DefaultValue("./data/documents") Path localRoot,
        @DefaultValue S3 s3) {

    /**
     * @param endpoint        for MinIO or another S3-compatible server, e.g. {@code http://localhost:9000}
     * @param accessKey       leave empty on AWS to use the default credential chain (IAM role, env vars…)
     * @param pathStyleAccess needed by MinIO
     * @param createBucket    create the bucket at start-up if missing (handy for MinIO in development)
     */
    public record S3(String bucket, @DefaultValue("us-east-1") String region, String endpoint, String accessKey,
                     String secretKey, @DefaultValue("false") boolean pathStyleAccess,
                     @DefaultValue("false") boolean createBucket) {
    }
}
