package com.bprr.casemanagement.documents.domain;

import com.bprr.casemanagement.shared.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileTypePolicyTest {

    private static final byte[] PDF = "%PDF-1.7\n...".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
    private static final byte[] EXE = {'M', 'Z', (byte) 0x90, 0, 3, 0};
    private static final byte[] ZIP = {'P', 'K', 3, 4, 20, 0};
    private static final byte[] OLE2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};

    private final FileTypePolicy policy = new FileTypePolicy(Set.of("pdf", "png", "txt", "docx", "doc"),
            Set.of("application/pdf", "image/png", "text/plain",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/msword"));

    @Test
    void sniffsCommonFormats() {
        assertThat(FileContent.sniff(PDF)).isEqualTo(FileContent.PDF);
        assertThat(FileContent.sniff(PNG)).isEqualTo(FileContent.PNG);
        assertThat(FileContent.sniff(ZIP)).isEqualTo(FileContent.ZIP);
        assertThat(FileContent.sniff(OLE2)).isEqualTo(FileContent.OLE2);
        assertThat(FileContent.sniff(EXE)).isEqualTo(FileContent.EXECUTABLE);
        assertThat(FileContent.sniff("#!/bin/sh\nrm -rf /".getBytes())).isEqualTo(FileContent.EXECUTABLE);
        assertThat(FileContent.sniff("plain words, ünïcode".getBytes(StandardCharsets.UTF_8))).isEqualTo(FileContent.TEXT);
        assertThat(FileContent.sniff(new byte[]{1, 0, 2})).isEqualTo(FileContent.UNKNOWN);
    }

    @Test
    void acceptsFilesWhoseContentMatchesAndReturnsTheCanonicalType() {
        assertThat(policy.check("Report.PDF", PDF)).isEqualTo("application/pdf");
        assertThat(policy.check("notes.txt", "hello".getBytes())).isEqualTo("text/plain");
        assertThat(policy.check("letter.docx", ZIP)).startsWith("application/vnd.openxmlformats");
        assertThat(policy.check("old.doc", OLE2)).isEqualTo("application/msword");
    }

    @Test
    void refusesARenamedProgram() {
        assertThatThrownBy(() -> policy.check("invoice.pdf", EXE))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("program");
        assertThatThrownBy(() -> policy.check("notes.txt", EXE))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("program");
    }

    @Test
    void refusesContentThatDoesNotMatchTheExtension() {
        assertThatThrownBy(() -> policy.check("photo.png", PDF))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("does not match its .png");
        assertThatThrownBy(() -> policy.check("data.txt", new byte[]{1, 0, 2}))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void refusesExtensionsAndTypesThatAreNotAllowed() {
        assertThatThrownBy(() -> policy.check("setup.exe", EXE))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining(".exe cannot be uploaded");
        assertThatThrownBy(() -> policy.check("README", "x".getBytes()))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("(no extension)");
        var noPng = new FileTypePolicy(Set.of("png"), Set.of("application/pdf"));
        assertThatThrownBy(() -> noPng.check("a.png", PNG))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("image/png");
    }

    @Test
    void refusesConfiguringAnExtensionWithoutAContentCheck() {
        assertThatThrownBy(() -> new FileTypePolicy(Set.of("pdf", "exe"), Set.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("exe");
    }

    @Test
    void extensionsAreFoundSafely() {
        assertThat(FileNames.extension("a.tar.GZ")).isEqualTo("gz");
        assertThat(FileNames.extension(".hidden")).isNull();
        assertThat(FileNames.extension("trailing.")).isNull();
        assertThat(FileNames.extension("none")).isNull();
    }
}
