package com.bprr.casemanagement.documents.infrastructure.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StorageServicesTest {

    @Test
    void localStorageRoundTripsAndStaysInsideItsFolder(@TempDir Path root) throws Exception {
        var storage = new LocalDocumentStorageService(root);
        storage.store("cases/1/documents/2/v1-a.txt", new ByteArrayInputStream("hi".getBytes()), 2, "text/plain");

        assertThat(storage.load("cases/1/documents/2/v1-a.txt").getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo("hi");
        assertThatThrownBy(() -> storage.load("cases/1/missing")).isInstanceOf(FileNotFoundException.class);
        assertThatThrownBy(() -> storage.load("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
        storage.delete("cases/1/documents/2/v1-a.txt");
        assertThatThrownBy(() -> storage.load("cases/1/documents/2/v1-a.txt")).isInstanceOf(FileNotFoundException.class);
        assertThat(storage.provider()).isEqualTo("LOCAL");
    }

    @Test
    void s3StorageSendsTheRightRequests() throws Exception {
        S3Client s3 = mock(S3Client.class);
        var storage = new S3DocumentStorageService(s3, "docs");

        storage.store("cases/1/k", new ByteArrayInputStream(new byte[5]), 5, "application/pdf");
        var put = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3).putObject(put.capture(), any(RequestBody.class));
        assertThat(put.getValue().bucket()).isEqualTo("docs");
        assertThat(put.getValue().key()).isEqualTo("cases/1/k");
        assertThat(put.getValue().contentType()).isEqualTo("application/pdf");
        assertThat(put.getValue().contentLength()).isEqualTo(5);

        when(s3.getObject(any(GetObjectRequest.class))).thenThrow(NoSuchKeyException.builder().build());
        assertThatThrownBy(() -> storage.load("gone")).isInstanceOf(FileNotFoundException.class);

        storage.delete("cases/1/k");
        verify(s3).deleteObject(DeleteObjectRequest.builder().bucket("docs").key("cases/1/k").build());
    }

    @Test
    void minioIsS3WithItsOwnProviderName() {
        assertThat(new MinioDocumentStorageService(mock(S3Client.class), "b").provider()).isEqualTo("MINIO");
        assertThat(new S3DocumentStorageService(mock(S3Client.class), "b").provider()).isEqualTo("S3");
    }
}
