package com.bprr.casemanagement.documents.domain;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * What the first bytes of a file say it is ("magic numbers"). Used so that a renamed program, for
 * example {@code virus.exe} uploaded as {@code invoice.pdf}, is refused.
 */
public enum FileContent {
    PDF, PNG, JPEG, GIF, WEBP,
    /** ZIP container: docx, xlsx, pptx, odt, ods… */
    ZIP,
    /** OLE2 compound file: doc, xls, ppt, msg. */
    OLE2,
    RTF,
    /** No binary markers and no NUL bytes. */
    TEXT,
    /** A Windows, Linux or macOS program, a Java class or a script with a #! line. Always refused. */
    EXECUTABLE,
    UNKNOWN;

    /** How many bytes {@link #sniff} looks at. */
    public static final int HEAD_SIZE = 8192;

    public static FileContent sniff(byte[] head) {
        if (head.length == 0) {
            return UNKNOWN;
        }
        if (startsWith(head, 'M', 'Z') || startsWith(head, 0x7F, 'E', 'L', 'F')
                || startsWith(head, 0xFE, 0xED, 0xFA, 0xCE) || startsWith(head, 0xFE, 0xED, 0xFA, 0xCF)
                || startsWith(head, 0xCE, 0xFA, 0xED, 0xFE) || startsWith(head, 0xCF, 0xFA, 0xED, 0xFE)
                || startsWith(head, 0xCA, 0xFE, 0xBA, 0xBE) || startsWith(head, '#', '!')) {
            return EXECUTABLE;
        }
        if (startsWith(head, '%', 'P', 'D', 'F', '-')) {
            return PDF;
        }
        if (startsWith(head, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return PNG;
        }
        if (startsWith(head, 0xFF, 0xD8, 0xFF)) {
            return JPEG;
        }
        if (startsWith(head, 'G', 'I', 'F', '8', '7', 'a') || startsWith(head, 'G', 'I', 'F', '8', '9', 'a')) {
            return GIF;
        }
        if (head.length >= 12 && startsWith(head, 'R', 'I', 'F', 'F')
                && new String(Arrays.copyOfRange(head, 8, 12), StandardCharsets.US_ASCII).equals("WEBP")) {
            return WEBP;
        }
        if (startsWith(head, 'P', 'K', 0x03, 0x04)) {
            return ZIP;
        }
        if (startsWith(head, 0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1)) {
            return OLE2;
        }
        if (startsWith(head, '{', '\\', 'r', 't', 'f')) {
            return RTF;
        }
        for (byte b : head) {
            if (b == 0) {
                return UNKNOWN;
            }
        }
        return TEXT;
    }

    private static boolean startsWith(byte[] data, int... prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((data[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
