package com.bprr.casemanagement.document;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;

/** {@code app.storage.*}: where uploaded documents are written. */
@ConfigurationProperties("app.storage")
public record StorageProperties(@DefaultValue("./data/documents") Path localRoot) {
}
