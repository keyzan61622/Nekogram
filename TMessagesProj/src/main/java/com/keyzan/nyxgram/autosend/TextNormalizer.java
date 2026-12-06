package com.keyzan.nyxgram.autosend;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Normalizes styled Unicode text, zero-width characters, smart quotes, and whitespace.
 */
public final class TextNormalizer {

    private static final Pattern ZERO_WIDTH_RE = Pattern.compile("[\\u200b-\\u200f\\u202a-\\u202e\\u2060-\\u206f\\ufeff]");
    private static final Pattern COMBINING_MARKS_RE = Pattern.compile("\\p{Mn}+");
    private static final Pattern MULTI_SPACE_RE = Pattern.compile("[ \\t]+");
    private static final Pattern ANY_SPACE_RE = Pattern.compile("\\s+");

    private TextNormalizer() {
    }

    public static String normalizeObfuscatedText(String text, boolean preserveNewlines) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String cleaned = ZERO_WIDTH_RE.matcher(text).replaceAll("");
        cleaned = cleaned
                .replace('\u2019', '\'')
                .replace('\u2018', '\'')
                .replace('\u201c', '"')
                .replace('\u201d', '"');
        String decomposed = Normalizer.normalize(cleaned, Normalizer.Form.NFKD);
        String stripped = COMBINING_MARKS_RE.matcher(decomposed).replaceAll("");
        if (preserveNewlines) {
            String[] rawLines = stripped.split("\\R", -1);
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < rawLines.length; i++) {
                String line = MULTI_SPACE_RE.matcher(rawLines[i]).replaceAll(" ").trim();
                if (i > 0) out.append('\n');
                out.append(line);
            }
            return out.toString().trim();
        }
        return ANY_SPACE_RE.matcher(stripped).replaceAll(" ").trim();
    }

    public static String normalizeAlnum(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return text.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static int countPaidPromoteChars(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        String cleaned = text
                .replace("\uD83D\uDECD\uFE0F", "")
                .replace("\uD83D\uDECD", "")
                .replace("\uD83D\uDE80", "")
                .replace("\ufe0f", "");
        return cleaned.trim().length();
    }
}
