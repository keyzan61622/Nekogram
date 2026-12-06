package com.keyzan.nyxgram.autosend;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pre-classification ignore filter for bots, blocked signatures/identities, admin test traps, and base notices.
 */
public final class IgnoreFilter {

    private static final String[] BLOCKED_IDENTITY_MARKERS = {
            "JGN REPLY",
            "JANGAN REPLY",
            "DO NOT REPLY",
            "CEKUBOTBOT"
    };

    private static final String[] BLOCKED_SIGNATURE_MARKERS = {
            "JGN REPLY",
            "JANGAN REPLY",
            "DO NOT REPLY",
            "CEKUBOTBOT",
            "PAIDPROMOTE",
            "PAID PROMOTE",
            "PAID COMPANY",
            "OPEN PROMO",
            "SEND WORDING",
            "AS SELLER"
    };

    private static final String[] BUYER_FWD_NAME_EXCEPTIONS = {
            "ACC WTB", "RBIO", "RC JGN", "KE ACC UTAMA", "JGN PC"
    };

    private static final Pattern WS_RE = Pattern.compile("\\s+");

    private IgnoreFilter() {
    }

    public static final class IgnoreResult {
        public final boolean ignored;
        public final String reason;

        public IgnoreResult(boolean ignored, String reason) {
            this.ignored = ignored;
            this.reason = reason == null ? "" : reason;
        }

        public static IgnoreResult allow() {
            return new IgnoreResult(false, "");
        }

        public static IgnoreResult ignore(String reason) {
            return new IgnoreResult(true, reason);
        }
    }

    private static String normalizeUpper(String value) {
        if (value == null || value.trim().isEmpty()) return "";
        String norm = TextNormalizer.normalizeObfuscatedText(value, false);
        return WS_RE.matcher(norm).replaceAll(" ").trim().toUpperCase(Locale.ROOT);
    }

    public static IgnoreResult shouldIgnoreMessage(
            boolean senderIsBot,
            String senderDisplayName,
            String senderUsername,
            String chatTitle,
            String postAuthor,
            String fwdFromName,
            String bodyText
    ) {
        if (postAuthor != null && !postAuthor.trim().isEmpty()) {
            String normSig = normalizeUpper(postAuthor);
            for (String marker : BLOCKED_SIGNATURE_MARKERS) {
                if (normSig.contains(marker)) {
                    return IgnoreResult.ignore("author_signature:" + postAuthor);
                }
            }
        }

        if (senderIsBot) {
            String botIdent = senderUsername != null && !senderUsername.isEmpty() ? senderUsername : senderDisplayName;
            return IgnoreResult.ignore("bot_sender:@" + (botIdent == null ? "bot" : botIdent));
        }

        String[] candidates = {senderDisplayName, senderUsername, chatTitle};
        for (int i = 0; i < candidates.length; i++) {
            String rawIdent = candidates[i];
            String norm = normalizeUpper(rawIdent);
            if (norm.isEmpty()) continue;
            for (String marker : BLOCKED_IDENTITY_MARKERS) {
                if (norm.contains(marker)) {
                    return IgnoreResult.ignore("blocked_identity:" + rawIdent);
                }
            }
            if (i < 2 && norm.contains("AS SELLER")) {
                return IgnoreResult.ignore("seller_identity:" + rawIdent);
            }
        }

        if (fwdFromName != null && !fwdFromName.trim().isEmpty()) {
            String normFwd = normalizeUpper(fwdFromName);
            if (!normFwd.isEmpty()) {
                boolean isBuyerFwdNote = false;
                for (String exc : BUYER_FWD_NAME_EXCEPTIONS) {
                    if (normFwd.contains(exc)) {
                        isBuyerFwdNote = true;
                        break;
                    }
                }
                boolean hasBuyerPrefix = MenfessPatterns.checkMenfessBuyerPrefix(bodyText, postAuthor, "").flagged;
                if (!isBuyerFwdNote && !hasBuyerPrefix) {
                    for (String marker : BLOCKED_IDENTITY_MARKERS) {
                        if (normFwd.contains(marker)) {
                            return IgnoreResult.ignore("blocked_identity:" + fwdFromName);
                        }
                    }
                }
            }
        }

        if (bodyText != null && !bodyText.trim().isEmpty()) {
            MenfessPatterns.CheckResult testTrap = MenfessPatterns.checkAdminTestOrBareTest(bodyText);
            if (testTrap.flagged) {
                return IgnoreResult.ignore(testTrap.reason);
            }
            MenfessPatterns.CheckResult notice = MenfessPatterns.checkBaseAdminOrRulesNotice(bodyText, postAuthor);
            if (notice.flagged) {
                return IgnoreResult.ignore(notice.reason);
            }
        }

        return IgnoreResult.allow();
    }
}
