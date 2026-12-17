package com.bprr.casemanagement.documents;

import com.bprr.casemanagement.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DocumentModuleIntegrationTest extends IntegrationTest {

    private static final byte[] PDF = "%PDF-1.7\n% test file\n".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0};

    @Autowired
    JdbcTemplate jdbc;

    private static MockMultipartFile file(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, "application/octet-stream", bytes);
    }

    private long upload(long caseId, String name, byte[] bytes) throws Exception {
        var result = mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId).file(file(name, bytes)).with(alice()))
                .andExpect(status().isCreated()).andReturn();
        return idOf(result.getResponse().getContentAsString());
    }

    @Test
    void theSameFileNameAgainAddsAVersion() throws Exception {
        long caseId = createCase();
        long first = upload(caseId, "notes.txt", "version one".getBytes());
        var second = mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId)
                        .file(file("NOTES.txt", "version two!".getBytes())).with(alice()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currentVersion").value(2))
                .andExpect(jsonPath("$.contentType").value("text/plain"))
                .andExpect(jsonPath("$.storageProvider").value("LOCAL"))
                .andReturn().getResponse().getContentAsString();
        assertThat(idOf(second)).isEqualTo(first);

        mvc.perform(get("/api/v1/cases/{id}/documents", caseId).with(viewer())).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/v1/documents/{id}/versions", first).with(viewer()))
                .andExpect(jsonPath("$[*].versionNumber", org.hamcrest.Matchers.contains(2, 1)))
                .andExpect(jsonPath("$[1].originalName").value("notes.txt"))
                .andExpect(jsonPath("$[0].uploadedBy").value("alice"));
        mvc.perform(get("/api/v1/documents/{id}/download", first).with(viewer()))
                .andExpect(content().string("version two!"));
        mvc.perform(get("/api/v1/documents/{id}/download", first).param("version", "1").with(viewer()))
                .andExpect(content().string("version one"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(get("/api/v1/documents/{id}/download", first).param("version", "9").with(viewer()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/cases/{id}/history", caseId).with(viewer()))
                .andExpect(jsonPath("$[*].newValue", hasItem("notes.txt (version 2)")));
    }

    @Test
    void renamedProgramsAndWrongContentAreRefused() throws Exception {
        long caseId = createCase();
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId).file(file("invoice.pdf", EXE)).with(alice()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("File content refused"));
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId).file(file("photo.png", PDF)).with(alice()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detected").value("PDF"));
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId).file(file("setup.exe", EXE)).with(alice()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Unsupported file type"));
        upload(caseId, "statement.pdf", PDF);
        assertThat(jdbc.queryForObject("select count(*) from documents where case_id = ?", Long.class, caseId))
                .isEqualTo(1);
    }

    @Test
    void deletingIsSoftAndArchivingMakesADocumentReadOnly() throws Exception {
        long caseId = createCase();
        long archived = upload(caseId, "contract.pdf", PDF);
        mvc.perform(post("/api/v1/documents/{id}/archive", archived).with(alice()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId).file(file("contract.pdf", PDF)).with(alice()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("archived")));
        mvc.perform(get("/api/v1/documents/{id}/download", archived).with(viewer())).andExpect(status().isOk());

        long deleted = upload(caseId, "draft.txt", "draft".getBytes());
        mvc.perform(delete("/api/v1/documents/{id}", deleted).with(alice())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/documents/{id}", deleted).with(supervisor())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/documents/{id}", deleted).with(viewer())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/cases/{id}/documents", caseId).with(viewer()))
                .andExpect(jsonPath("$[*].fileName", org.hamcrest.Matchers.contains("contract.pdf")));
        assertThat(jdbc.queryForObject("select status from documents where id = ?", String.class, deleted))
                .isEqualTo("DELETED");
        String key = jdbc.queryForObject("select object_key from document_versions where document_id = ?", String.class,
                deleted);
        assertThat(java.nio.file.Path.of("target/test-documents").resolve(key)).exists(); // kept for audit

        // Uploading the deleted name again starts a new document
        long again = upload(caseId, "draft.txt", "new draft".getBytes());
        assertThat(again).isNotEqualTo(deleted);
    }

    @Test
    void closedCasesAreReadOnlyAndViewsAndDownloadsAreRecorded() throws Exception {
        long caseId = createCase();
        assign(caseId, "alice");
        long doc = upload(caseId, "evidence.txt", "evidence".getBytes());
        mvc.perform(get("/api/v1/documents/{id}", doc).with(viewer())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/documents/{id}/download", doc).with(alice())).andExpect(status().isOk());

        mvc.perform(get("/api/v1/documents/{id}/access-history", doc).with(viewer())).andExpect(status().isForbidden());
        String history = mvc.perform(get("/api/v1/documents/{id}/access-history", doc).with(supervisor()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat((java.util.List<String>) JsonPath.read(history, "$.content[*].action"))
                .containsExactly("DOWNLOAD", "VIEW");
        assertThat((java.util.List<String>) JsonPath.read(history, "$.content[*].username"))
                .containsExactly("alice", "victor");

        changeStatus(caseId, "RESOLVED", 200);
        changeStatus(caseId, "CLOSED", 200);
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId).file(file("late.txt", "late".getBytes()))
                        .with(alice()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("reopen")));
        mvc.perform(get("/api/v1/documents/{id}/download", doc).with(viewer())).andExpect(status().isOk());
    }

    @Test
    void theAssigneeHearsAboutNewDocuments() throws Exception {
        long caseId = createCase();
        assign(caseId, "dora");
        upload(caseId, "photo-evidence.txt", "x".getBytes());

        mvc.perform(get("/api/v1/notifications").with(worker("dora")))
                .andExpect(jsonPath("$.content[0].type").value("DOCUMENT_UPLOADED"))
                .andExpect(jsonPath("$.content[0].message", containsString("photo-evidence.txt")));
    }

    @Test
    void documentsOfUnknownCasesAndOtherCasesAreNotFound() throws Exception {
        mvc.perform(multipart("/api/v1/cases/{id}/documents", 999_999).file(file("a.txt", "a".getBytes())).with(alice()))
                .andExpect(status().isNotFound());
        long caseA = createCase();
        long caseB = createCase();
        long doc = upload(caseA, "a.txt", "a".getBytes());
        mvc.perform(get("/api/v1/cases/{c}/documents/{d}/content", caseB, doc).with(viewer()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/cases/{c}/documents/{d}/content", caseA, doc).with(viewer()))
                .andExpect(status().isOk());
    }
}
