package com.bprr.casemanagement.documents.infrastructure.storage;

import com.bprr.casemanagement.documents.application.StorageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;

/** Builds the {@link DocumentStorageService} chosen by {@code app.storage.provider}. */
@Configuration(proxyBeanMethods = false)
class StorageConfiguration {

    private static final Logger log = LoggerFactory.getLogger(StorageConfiguration.class);

    @Bean
    DocumentStorageService documentStorageService(StorageProperties properties) throws IOException {
        String provider = properties.provider().trim().toLowerCase(Locale.ROOT);
        return switch (provider) {
            case "local" -> new LocalDocumentStorageService(properties.localRoot());
            case "s3" -> new S3DocumentStorageService(s3Client(properties.s3()), bucket(properties.s3()));
            case "minio" -> new MinioDocumentStorageService(s3Client(properties.s3()), bucket(properties.s3()));
            default -> throw new IllegalStateException(
                    "Unknown app.storage.provider '%s': use local, s3 or minio".formatted(properties.provider()));
        };
    }

    private static String bucket(StorageProperties.S3 s3) {
        if (!StringUtils.hasText(s3.bucket())) {
            throw new IllegalStateException("app.storage.s3.bucket is required for S3 and MinIO storage");
        }
        return s3.bucket();
    }

    static S3Client s3Client(StorageProperties.S3 settings) {
        var builder = S3Client.builder()
                .region(Region.of(settings.region()))
                .forcePathStyle(settings.pathStyleAccess());
        if (StringUtils.hasText(settings.endpoint())) {
            builder.endpointOverride(URI.create(settings.endpoint()));
        }
        builder.credentialsProvider(StringUtils.hasText(settings.accessKey())
                ? StaticCredentialsProvider.create(AwsBasicCredentials.create(settings.accessKey(), settings.secretKey()))
                : DefaultCredentialsProvider.builder().build());
        S3Client client = builder.build();
        if (settings.createBucket()) {
            try {
                client.headBucket(HeadBucketRequest.builder().bucket(settings.bucket()).build());
            } catch (NoSuchBucketException ex) {
                log.info("Creating bucket {}", settings.bucket());
                client.createBucket(CreateBucketRequest.builder().bucket(settings.bucket()).build());
            }
        }
        return client;
    }
}
