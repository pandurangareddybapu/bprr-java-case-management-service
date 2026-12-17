package com.bprr.casemanagement.documents.domain;

import org.springframework.util.StringUtils;

import java.util.Locale;

/** Safe file names from whatever a browser sends. */
public final class FileNames {

    private FileNames() {
    }

    /** Keeps only the file name part and strips characters that are unsafe in headers or paths. */
    public static String clean(String original) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(original == null ? "" : original));
        name = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").strip();
        if (name.isEmpty()) {
            return "document";
        }
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    /** The lower-case extension without the dot, or null when there is none. */
    public static String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0 || dot == fileName.length() - 1) {
            return null;
        }
        String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ext.length() > 20 ? null : ext;
    }
}
