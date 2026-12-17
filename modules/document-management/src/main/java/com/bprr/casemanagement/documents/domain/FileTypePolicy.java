package com.bprr.casemanagement.documents.domain;

import com.bprr.casemanagement.shared.BusinessRuleException;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Which files may be uploaded. A file passes when its extension is allowed, the MIME type that
 * extension stands for is allowed, and its first bytes match the extension. The stored MIME type comes
 * from the extension, never from the browser's claim.
 */
public final class FileTypePolicy {

    /** A known extension: the MIME type it is stored and served as, and the content it must have. */
    public record FileType(String mimeType, FileContent content) {
    }

    public static final Map<String, FileType> KNOWN_TYPES = Map.ofEntries(
            Map.entry("pdf", new FileType("application/pdf", FileContent.PDF)),
            Map.entry("png", new FileType("image/png", FileContent.PNG)),
            Map.entry("jpg", new FileType("image/jpeg", FileContent.JPEG)),
            Map.entry("jpeg", new FileType("image/jpeg", FileContent.JPEG)),
            Map.entry("gif", new FileType("image/gif", FileContent.GIF)),
            Map.entry("webp", new FileType("image/webp", FileContent.WEBP)),
            Map.entry("txt", new FileType("text/plain", FileContent.TEXT)),
            Map.entry("csv", new FileType("text/csv", FileContent.TEXT)),
            Map.entry("eml", new FileType("message/rfc822", FileContent.TEXT)),
            Map.entry("rtf", new FileType("application/rtf", FileContent.RTF)),
            Map.entry("doc", new FileType("application/msword", FileContent.OLE2)),
            Map.entry("xls", new FileType("application/vnd.ms-excel", FileContent.OLE2)),
            Map.entry("ppt", new FileType("application/vnd.ms-powerpoint", FileContent.OLE2)),
            Map.entry("msg", new FileType("application/vnd.ms-outlook", FileContent.OLE2)),
            Map.entry("docx", new FileType(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document", FileContent.ZIP)),
            Map.entry("xlsx", new FileType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", FileContent.ZIP)),
            Map.entry("pptx", new FileType(
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation", FileContent.ZIP)),
            Map.entry("odt", new FileType("application/vnd.oasis.opendocument.text", FileContent.ZIP)),
            Map.entry("ods", new FileType("application/vnd.oasis.opendocument.spreadsheet", FileContent.ZIP)));

    private final Set<String> allowedExtensions;
    private final Set<String> allowedMimeTypes;

    public FileTypePolicy(Set<String> allowedExtensions, Set<String> allowedMimeTypes) {
        this.allowedExtensions = allowedExtensions.stream().map(e -> e.toLowerCase(Locale.ROOT).replace(".", ""))
                .collect(Collectors.toUnmodifiableSet());
        this.allowedMimeTypes = allowedMimeTypes.stream().map(m -> m.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        var unknown = this.allowedExtensions.stream().filter(e -> !KNOWN_TYPES.containsKey(e)).sorted().toList();
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("No content check is known for extension(s) " + unknown
                    + "; known: " + KNOWN_TYPES.keySet().stream().sorted().toList());
        }
    }

    /**
     * @return the MIME type to store the file as
     * @throws BusinessRuleException when the file is refused, with the reason
     */
    public String check(String fileName, byte[] head) {
        String extension = FileNames.extension(fileName);
        if (extension == null || !allowedExtensions.contains(extension)) {
            throw new BusinessRuleException("Unsupported file type",
                    "Files of type %s cannot be uploaded. Allowed: %s.".formatted(
                            extension == null ? "(no extension)" : "." + extension,
                            allowedExtensions.stream().sorted().map(e -> "." + e).collect(Collectors.joining(", "))),
                    Map.of("extension", extension == null ? "" : extension));
        }
        FileType type = KNOWN_TYPES.get(extension);
        if (!allowedMimeTypes.contains(type.mimeType())) {
            throw new BusinessRuleException("Unsupported file type",
                    "Files of type %s are not allowed.".formatted(type.mimeType()), Map.of("contentType", type.mimeType()));
        }
        FileContent actual = FileContent.sniff(head);
        if (actual == FileContent.EXECUTABLE) {
            throw new BusinessRuleException("File content refused",
                    "The file looks like a program or script and cannot be uploaded.", Map.of());
        }
        if (actual != type.content()) {
            throw new BusinessRuleException("File content refused",
                    "The content of the file does not match its .%s extension.".formatted(extension),
                    Map.of("expected", type.content().name(), "detected", actual.name()));
        }
        return type.mimeType();
    }
}
