package com.bprr.casemanagement.documents.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class FileNamesTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "report.pdf              | report.pdf",
            "../../etc/passwd        | passwd",
            "C:\\\\docs\\\\scan.png  | scan.png",
            "'a\"b<c>.txt'           | a_b_c_.txt",
            "''                      | document"
    })
    void cleansFileNames(String original, String expected) {
        assertThat(FileNames.clean(original)).isEqualTo(expected);
    }
}
