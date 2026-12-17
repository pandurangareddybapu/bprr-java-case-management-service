package com.bprr.casemanagement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.modulith.Modulithic;

/**
 * The single deployable application. Business modules live in their own Maven modules
 * (modules/*) under this base package; Spring Modulith treats each direct sub-package
 * as an application module and verifies their boundaries in tests.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@Modulithic(systemName = "Case Management Platform", sharedModules = "shared")
public class CaseManagementApplication {

    public static void main(String[] args) {
        SpringApplication.run(CaseManagementApplication.class, args);
    }
}
