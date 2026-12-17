package com.bprr.casemanagement.document;

import com.bprr.casemanagement.dto.DocumentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/cases/{caseId}/documents")
@Tag(name = "Documents", description = "Files attached to a case")
public class CaseDocumentController {

    private final CaseDocumentService service;

    public CaseDocumentController(CaseDocumentService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a document (multipart field name: file)")
    public DocumentResponse upload(@PathVariable Long caseId, @RequestPart("file") MultipartFile file) {
        return service.upload(caseId, file);
    }

    @GetMapping
    @Operation(summary = "List the documents of a case")
    public List<DocumentResponse> list(@PathVariable Long caseId) {
        return service.list(caseId);
    }

    @GetMapping("/{documentId}/content")
    @Operation(summary = "Download a document")
    public ResponseEntity<Resource> download(@PathVariable Long caseId, @PathVariable Long documentId) {
        var content = service.download(caseId, documentId);
        var metadata = content.metadata();
        // Always download, never render inline, so an uploaded HTML file cannot run in the browser.
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(metadata.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(metadata.contentType()))
                .contentLength(metadata.sizeBytes())
                .body(content.resource());
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a document")
    public void delete(@PathVariable Long caseId, @PathVariable Long documentId) {
        service.delete(caseId, documentId);
    }
}
