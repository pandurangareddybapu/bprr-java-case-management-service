package com.bprr.casemanagement.documents.application;

import com.bprr.casemanagement.documents.domain.FileTypePolicy;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

import java.util.Set;

/**
 * {@code app.documents.*}: what may be uploaded.
 *
 * @param maxSize             largest file accepted (the multipart limit {@code MAX_UPLOAD_SIZE} must be at least this)
 * @param allowedExtensions   file extensions accepted; each must be one with a known content check
 * @param allowedContentTypes MIME types accepted; empty means every type of an allowed extension
 */
@ConfigurationProperties("app.documents")
public record DocumentProperties(
        @DefaultValue("20MB") DataSize maxSize,
        @DefaultValue({"pdf", "png", "jpg", "jpeg", "gif", "webp", "txt", "csv", "eml", "rtf", "doc", "docx",
                "xls", "xlsx", "ppt", "pptx", "msg", "odt", "ods"}) Set<String> allowedExtensions,
        @DefaultValue Set<String> allowedContentTypes) {

    public FileTypePolicy policy() {
        Set<String> mimeTypes = allowedContentTypes.isEmpty()
                ? Set.copyOf(FileTypePolicy.KNOWN_TYPES.values().stream().map(FileTypePolicy.FileType::mimeType).toList())
                : allowedContentTypes;
        return new FileTypePolicy(allowedExtensions, mimeTypes);
    }
}
