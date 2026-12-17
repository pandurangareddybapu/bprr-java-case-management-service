package com.bprr.casemanagement.platform.web;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    @Test
    void integrityViolationsBecome409WithoutLeakingSql() {
        var problem = new GlobalExceptionHandler().handleIntegrity(new DataIntegrityViolationException("x",
                new SQLException("duplicate key value violates unique constraint \"uk_secret_table\"")));
        assertThat(problem.getStatus()).isEqualTo(409);
        assertThat(problem.getTitle()).isEqualTo("Data conflict");
        assertThat(problem.getDetail()).doesNotContain("uk_secret_table");
    }
}
