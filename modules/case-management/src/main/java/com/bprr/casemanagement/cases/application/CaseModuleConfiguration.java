package com.bprr.casemanagement.cases.application;

import com.bprr.casemanagement.cases.domain.CaseDomainService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(CaseModuleProperties.class)
class CaseModuleConfiguration {

    @Bean
    CaseDomainService caseDomainService(CaseModuleProperties properties) {
        return new CaseDomainService(properties.maxHierarchyDepth());
    }
}
