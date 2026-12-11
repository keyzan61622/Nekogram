package app.nyxgram.autosend;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Pure-Java data models for Nyxgram's local WTBS keyword auto-send engine.
 */
public final class AutoSendModels {

    private AutoSendModels() {
    }

    public static class AutoSendRule {
        public String id = UUID.randomUUID().toString();
        public String name = "";
        public boolean enabled = true;
        public List<String> positiveKeywords = new ArrayList<>();
        public List<String> negativeKeywords = new ArrayList<>();
        public String replyTemplate = "Ready {product_name} kak {sender}, silakan DM ya.";
        public double productPrice = 0.0;
        public String productCategory = "";
        public boolean matchAllWtb = false;

        public AutoSendRule() {
        }

        public AutoSendRule(
                String name,
                boolean enabled,
                List<String> positiveKeywords,
                List<String> negativeKeywords,
                String replyTemplate,
                double productPrice,
                String productCategory,
                boolean matchAllWtb
        ) {
            this.name = name == null ? "" : name;
            this.enabled = enabled;
            if (positiveKeywords != null) this.positiveKeywords = new ArrayList<>(positiveKeywords);
            if (negativeKeywords != null) this.negativeKeywords = new ArrayList<>(negativeKeywords);
            if (replyTemplate != null) this.replyTemplate = replyTemplate;
            this.productPrice = productPrice;
            this.productCategory = productCategory == null ? "" : productCategory;
            this.matchAllWtb = matchAllWtb;
        }
    }

    public static class AutoSendConfig {
        public boolean enabled = false;
        public boolean dryRunConfirmMode = false;
        public boolean strictWtbFilter = true;
        public boolean paidPromoteDetection = true;
        public boolean channelPostsOnly = false;
        public boolean basewibPriceGuardEnabled = true;
        public boolean backgroundKeepAlive = true;
        public boolean subtleTextVariation = true;
        public int minDelayMs = 2000;
        public int maxDelayMs = 5000;
        public int perChatCooldownSec = 8;
        public int maxRepliesPerMinute = 5;
        public int charLimit = 80;
        public boolean charLimitEnabled = true;
        public String starsRateTier = "firsthand";
    }

    public static class MatchResult {
        public final boolean matched;
        public final AutoSendRule rule;
        public final String matchedKeyword;
        public final String reason;
        public final String suggestedReply;

        public MatchResult(boolean matched, AutoSendRule rule, String matchedKeyword, String reason, String suggestedReply) {
            this.matched = matched;
            this.rule = rule;
            this.matchedKeyword = matchedKeyword == null ? "" : matchedKeyword;
            this.reason = reason == null ? "" : reason;
            this.suggestedReply = suggestedReply == null ? "" : suggestedReply;
        }

        public static MatchResult noMatch(String reason) {
            return new MatchResult(false, null, "", reason, "");
        }
    }

    public static class LogEntry {
        public long timestampMs;
        public String type;
        public long chatId;
        public String chatTitle;
        public int messageId;
        public String senderName;
        public String ruleName;
        public String detail;

        public LogEntry() {
        }

        public LogEntry(long timestampMs, String type, long chatId, String chatTitle, int messageId, String senderName, String ruleName, String detail) {
            this.timestampMs = timestampMs;
            this.type = type == null ? "" : type;
            this.chatId = chatId;
            this.chatTitle = chatTitle == null ? "" : chatTitle;
            this.messageId = messageId;
            this.senderName = senderName == null ? "" : senderName;
            this.ruleName = ruleName == null ? "" : ruleName;
            this.detail = detail == null ? "" : detail;
        }
    }

    public static List<String> parseKeywordsCsv(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String[] parts = raw.split("[,\\r\\n]+");
        List<String> out = new ArrayList<>();
        for (String part : parts) {
            String clean = part.trim();
            if (!clean.isEmpty()) {
                out.add(clean);
            }
        }
        return out;
    }

    public static List<String> parsePositiveKeywords(String raw) {
        return raw == null ? Collections.emptyList() : parseKeywordsCsv(raw.replaceAll("[ \\t]+/[ \\t]+", ","));
    }

    public static String joinKeywordsCsv(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String kw : keywords) {
            if (kw == null) continue;
            String clean = kw.trim();
            if (clean.isEmpty()) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(clean);
        }
        return sb.toString();
    }

    /**
     * Normalizes Bot API (-100xxxxxxxxxx) or positive chat IDs to Telegram Android's dialogId format (-chatId).
     */
    public static long normalizeDialogId(long rawId) {
        if (rawId == 0L) {
            return 0L;
        }
        long abs = Math.abs(rawId);
        String digits = String.valueOf(abs);
        if (digits.startsWith("100") && digits.length() >= 11) {
            try {
                long stripped = Long.parseLong(digits.substring(3));
                if (stripped > 0L) {
                    return -stripped;
                }
            } catch (NumberFormatException ignore) {
            }
        }
        return -abs;
    }
}
