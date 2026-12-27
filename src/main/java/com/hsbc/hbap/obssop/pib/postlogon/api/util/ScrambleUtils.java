package com.hsbc.hbap.obssop.pib.postlogon.api.util;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * DEMO-ONLY deterministic ID obfuscation and Base64 encoding.
 * WARNING: This is NOT security encryption and MUST NOT be used to protect real customer data.
 */
public final class ScrambleUtils {

    public ScrambleUtils() {
    }

    /** Reversible demo scramble: rotates ASCII alphanumerics by +3 with position-dependent shift. */
    public String scramble(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch >= 'A' && ch <= 'Z') {
                builder.append((char) ('A' + (ch - 'A' + 3 + (i % 5)) % 26));
            } else if (ch >= 'a' && ch <= 'z') {
                builder.append((char) ('a' + (ch - 'a' + 3 + (i % 5)) % 26));
            } else if (ch >= '0' && ch <= '9') {
                builder.append((char) ('0' + (ch - '0' + 3 + (i % 5)) % 10));
            } else {
                builder.append(ch);
            }
        }
        return builder.toString();
    }

    /** Right-pads with spaces to exactly {@code length} characters, truncating only if longer. */
    public String padRight(String value, int length) {
        String safe = value == null ? "" : value;
        if (safe.length() >= length) {
            return safe.substring(0, length);
        }
        return safe + " ".repeat(length - safe.length());
    }

    /** UTF-8 Base64 encoding; demo-only, not security encryption. */
    public String base64(String value) {
        return Base64.getEncoder().encodeToString((value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
    }

    public String encodeScrambledPadded(String value, int length) {
        return base64(padRight(scramble(value), length));
    }
}
