package com.bprr.casemanagement.documents.infrastructure.storage;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Keeps files under a folder on the local disk. Fine for one instance; use S3 or MinIO for several. */
public class LocalDocumentStorageService implements DocumentStorageService {

    private final Path root;

    public LocalDocumentStorageService(Path root) throws IOException {
        this.root = root.toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }

    @Override
    public String provider() {
        return "LOCAL";
    }

    @Override
    public void store(String objectKey, InputStream content, long sizeBytes, String contentType) throws IOException {
        Path target = resolve(objectKey);
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
        try {
            Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Override
    public Resource load(String objectKey) throws IOException {
        Path path = resolve(objectKey);
        if (!Files.isRegularFile(path)) {
            throw new FileNotFoundException(objectKey);
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String objectKey) throws IOException {
        Files.deleteIfExists(resolve(objectKey));
    }

    /** Resolves a key inside the root and refuses anything that would escape it. */
    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return path;
    }
}
