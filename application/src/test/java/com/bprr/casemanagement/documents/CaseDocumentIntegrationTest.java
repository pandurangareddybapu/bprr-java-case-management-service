package com.bprr.casemanagement.documents;

import com.bprr.casemanagement.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CaseDocumentIntegrationTest extends IntegrationTest {

    @Test
    void uploadsListsDownloadsAndDeletesDocuments() throws Exception {
        long caseId = createCase();
        var file = new MockMultipartFile("file", "../../evidence.txt", "text/plain",
                "hello world".getBytes(StandardCharsets.UTF_8));

        var upload = mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId).file(file).with(alice()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("evidence.txt"))
                .andExpect(jsonPath("$.sizeBytes").value(11))
                .andExpect(jsonPath("$.sha256")
                        .value("b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9"))
                .andReturn();
        long docId = idOf(upload.getResponse().getContentAsString());

        mvc.perform(get("/api/v1/cases/{id}/documents", caseId).with(viewer()))
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(get("/api/v1/cases/{id}/documents/{doc}/content", caseId, docId).with(viewer()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("attachment;")))
                .andExpect(content().string("hello world"));

        mvc.perform(delete("/api/v1/cases/{id}/documents/{doc}", caseId, docId).with(supervisor()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/cases/{id}/documents/{doc}/content", caseId, docId).with(viewer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsEmptyFile() throws Exception {
        long caseId = createCase();
        var empty = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);
        mvc.perform(multipart("/api/v1/cases/{id}/documents", caseId).file(empty).with(alice()))
                .andExpect(status().isConflict());
    }

    @Test
    void managesParties() throws Exception {
        long caseId = createCase();
        var added = mvc.perform(post("/api/v1/cases/{id}/parties", caseId).with(alice())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Jane Doe","role":"CLAIMANT","email":"jane@example.com"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLAIMANT"))
                .andReturn();
        long partyId = idOf(added.getResponse().getContentAsString());

        mvc.perform(post("/api/v1/cases/{id}/parties", caseId).with(alice())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"X","role":"WITNESS","email":"not-an-email"}
                                """))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/cases/{id}/parties", caseId).with(alice()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Jane Doe"));

        mvc.perform(delete("/api/v1/cases/{id}/parties/{partyId}", caseId, partyId).with(supervisor()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/cases/{id}/parties", caseId).with(alice()))
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
