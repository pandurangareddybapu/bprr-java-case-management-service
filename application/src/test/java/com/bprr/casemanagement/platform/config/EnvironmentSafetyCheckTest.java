package com.bprr.casemanagement.platform.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnvironmentSafetyCheckTest {

    private static MockEnvironment env(String... profiles) {
        var env = new MockEnvironment();
        env.setActiveProfiles(profiles);
        return env;
    }

    @Test
    void sharedEnvironmentsRefuseDemoLoginsInMemoryDatabasesAndTheLocalProfile() {
        var prod = env("prod").withProperty("app.security.mode", "basic")
                .withProperty("spring.datasource.url", "jdbc:h2:mem:x");
        assertThat(EnvironmentSafetyCheck.problems(prod)).hasSize(2);
        assertThatThrownBy(() -> new EnvironmentSafetyCheck(prod))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("basic");
        assertThat(EnvironmentSafetyCheck.problems(env("uat", "local")
                .withProperty("spring.datasource.url", "jdbc:postgresql://db/x")))
                .singleElement().asString().contains("'local'");
    }

    @Test
    void aProperlyConfiguredSharedEnvironmentStarts() {
        var sit = env("sit").withProperty("app.security.mode", "jwt")
                .withProperty("spring.datasource.url", "jdbc:postgresql://db:5432/cases");
        assertThat(EnvironmentSafetyCheck.problems(sit)).isEmpty();
    }

    @Test
    void developerAndDevProfilesAreNotChecked() {
        var local = env("local").withProperty("app.security.mode", "basic")
                .withProperty("spring.datasource.url", "jdbc:h2:mem:x");
        assertThat(EnvironmentSafetyCheck.problems(local)).isEmpty();
        assertThat(EnvironmentSafetyCheck.problems(env("dev").withProperty("app.security.mode", "basic"))).isEmpty();
    }
}
