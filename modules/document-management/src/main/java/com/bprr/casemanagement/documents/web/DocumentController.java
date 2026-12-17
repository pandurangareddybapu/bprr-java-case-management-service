package com.bprr.casemanagement.documents.web;

import com.bprr.casemanagement.documents.application.DocumentService;
import com.bprr.casemanagement.documents.application.DocumentViews.AccessView;
import com.bprr.casemanagement.documents.application.DocumentViews.DocumentContent;
import com.bprr.casemanagement.documents.application.DocumentViews.DocumentView;
import com.bprr.casemanagement.documents.application.DocumentViews.VersionView;
import com.bprr.casemanagement.shared.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@Tag(name = "Documents", description = "Files attached to cases: versions, archive, soft delete, access history")
class DocumentController {

    private final DocumentService documents;

    DocumentController(DocumentService documents) {
        this.documents = documents;
    }

    @PostMapping(path = "/api/v1/cases/{caseId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a file to a case (multipart field: file). The same file name again adds a version")
    DocumentView upload(@PathVariable Long caseId, @RequestPart("file") MultipartFile file) {
        return documents.upload(caseId, file);
    }

    @GetMapping("/api/v1/cases/{caseId}/documents")
    @Operation(summary = "The documents of a case (deleted ones left out)")
    List<DocumentView> list(@PathVariable Long caseId) {
        return documents.list(caseId);
    }

    @GetMapping("/api/v1/documents/{documentId}")
    @Operation(summary = "A document's details and its current version")
    DocumentView get(@PathVariable Long documentId) {
        return documents.get(documentId);
    }

    @GetMapping("/api/v1/documents/{documentId}/download")
    @Operation(summary = "Download a document (the current version, or ?version=n)")
    ResponseEntity<Resource> download(@PathVariable Long documentId,
                                      @RequestParam(required = false) Integer version) {
        return file(documents.download(documentId, version));
    }

    @GetMapping("/api/v1/documents/{documentId}/versions")
    @Operation(summary = "Every version of a document, newest first")
    List<VersionView> versions(@PathVariable Long documentId) {
        return documents.versions(documentId);
    }

    @PostMapping(path = "/api/v1/documents/{documentId}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a new version of a document (multipart field: file)")
    DocumentView uploadVersion(@PathVariable Long documentId, @RequestPart("file") MultipartFile file) {
        return documents.uploadVersion(documentId, file);
    }

    @PostMapping("/api/v1/documents/{documentId}/archive")
    @Operation(summary = "Make a document read-only (still downloadable)")
    DocumentView archive(@PathVariable Long documentId) {
        return documents.archive(documentId);
    }

    @DeleteMapping("/api/v1/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a document (soft delete: its files are kept for audit)")
    void delete(@PathVariable Long documentId) {
        documents.delete(documentId);
    }

    @GetMapping("/api/v1/documents/{documentId}/access-history")
    @Operation(summary = "Who viewed or downloaded the document, newest first")
    PageResponse<AccessView> accessHistory(@PathVariable Long documentId,
                                           @PageableDefault(size = 50, sort = "accessedAt",
                                                   direction = Sort.Direction.DESC) Pageable pageable) {
        return documents.accessHistory(documentId, pageable);
    }

    @GetMapping("/api/v1/cases/{caseId}/documents/{documentId}/content")
    @Operation(summary = "Same as GET /documents/{id}/download (kept for existing clients)", deprecated = true)
    ResponseEntity<Resource> downloadLegacy(@PathVariable Long caseId, @PathVariable Long documentId) {
        return file(documents.download(documents.requireInCase(caseId, documentId), null));
    }

    @DeleteMapping("/api/v1/cases/{caseId}/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Same as DELETE /documents/{id} (kept for existing clients)", deprecated = true)
    void deleteLegacy(@PathVariable Long caseId, @PathVariable Long documentId) {
        documents.delete(documents.requireInCase(caseId, documentId));
    }

    /** Always a download, never rendered inline, so an uploaded file cannot run in the browser. */
    private static ResponseEntity<Resource> file(DocumentContent content) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(content.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(content.contentType()))
                .contentLength(content.sizeBytes())
                .body(content.resource());
    }
}
