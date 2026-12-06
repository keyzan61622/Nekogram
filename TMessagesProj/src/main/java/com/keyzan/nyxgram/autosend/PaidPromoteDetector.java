package com.keyzan.nyxgram.autosend;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Multi-factor Paid Promote / advertisement detector.
 */
public final class PaidPromoteDetector {

    public static final int DEFAULT_WTB_MAX_LENGTH = 80;

    private static final String[] WTB_INTENT_PATTERNS = {
            "\\bwtb\\b", "\\bcari\\b", "\\bdicari\\b", "\\bnyari\\b", "\\bmencari\\b",
            "\\bbutuh\\b", "\\bdibutuhkan\\b", "\\bbth\\b", "\\bmau\\s+beli\\b", "\\bmw\\s+beli\\b",
            "\\bpengen\\s+beli\\b", "\\bmau\\b", "\\bmw\\b", "\\badakah\\b", "\\bada\\s+kah\\b",
            "\\bada\\s+ga\\b", "\\bada\\s+gak\\b", "\\bada\\s+yg\\b", "\\bada\\s+yang\\b",
            "\\bready\\s+kah\\b", "\\bready\\s+ga\\b", "\\bready\\s+gak\\b", "\\brekomen\\s+seller\\b",
            "\\binfo\\s+seller\\b", "\\bspill\\s+seller\\b", "\\bsiap\\s+tampung\\b", "\\btampung\\b",
            "\\bbudget\\b", "\\btawarin\\b", "\\bt\\.?\\s*u\\b", "\\bhintp\\b", "\\bhint\\s+price\\b",
            "\\bsebut\\s+(?:pl|price|harga|fee)\\b", "\\bsbut\\s+(?:pl|fee)\\b", "\\bsbt\\s+harga\\b",
            "\\bdrop\\s+(?:pl|price|fee|result)\\b", "\\bsend\\s+(?:pl|price|fee)\\b",
            "\\b(?:jasa|joki|joktug|jaspay|jasdit|jastip)\\b",
            "(?<!don't\\s)(?<!no\\s)(?<!not\\s)\\bneed\\b", "\\blooking\\s+for\\b", "\\bwant\\s+to\\s+buy\\b"
    };

    private static final String[] PROMO_WORDING_PATTERNS = {
            "\\bwts\\b", "\\bfor\\s+sale\\b", "\\bopen\\s+order\\b", "\\bopen\\s+jasa\\b",
            "\\bopen\\s+(?:paid\\s+promote|pp|promo|slot|jaspin|jokspin|reseller|hirmin)\\b",
            "\\bhirmin\\b", "\\bhiring\\s+admin\\b", "\\bjaseb\\b", "\\bjasa\\s+sebar\\b",
            "\\bjasa\\s+post\\b", "\\bready\\s+stock\\b", "\\bready\\s+stok\\b",
            "\\bprice\\s*list\\b", "\\bkatalog\\b", "\\btestimoni\\b", "\\btrusted\\s+(?:seller|with)\\b",
            "\\bpromo\\b", "\\bpaket\\s+(?:promo|bundle|bc)\\b", "\\bbundle\\s+(?:bc|pp|mf)\\b",
            "\\bflash\\s+sale\\b", "\\bgiveaway\\b", "#paidpromote\\b", "\\bdiskon\\b",
            "\\bpotongan\\s+harga\\b", "\\bslot\\s+terbatas\\b", "\\byuk\\s+order\\b",
            "\\bburuan\\s+order\\b", "\\bbounty\\b", "\\blowongan\\b", "\\bopen\\s+member\\b",
            "\\bopen\\s+reseller\\b", "\\bjoin\\s+resel\\b", "\\bbot\\s+auto\\s+order\\b",
            "\\bauto\\s+order\\b", "\\btersedia\\s+aplikasi\\b", "\\bmenjual\\s+berbagai\\b",
            "\\bjual\\s+berbagai\\b", "\\bjual\\s+santai\\b", "\\bdijual\\b", "\\bas\\s+seller\\b",
            "\\bgaransi\\s+full\\b", "\\byuk\\s+mampir\\b", "\\bjajan\\s+di\\b", "\\bjajan\\?",
            "\\btestimonials?\\b", "\\btest[!1i]e\\b", "\\bproofs?\\s*(?:at|on|in|:)\\b",
            "\\bfull\\s+refund\\b", "\\border\\s+bot\\b", "\\buser\\s*b[o0]t\\b",
            "\\bavail\\s+(?:formless|pay\\s+akhir|acc\\s+buyer)\\b",
            "\\bfast\\s+respon\\s*[&,+]\\s*(?:process|proses)\\b", "\\badalah\\s+bot\\b"
    };

    private static final String[] CTA_PATTERNS = {
            "\\bhubungi\\s+admin\\b", "\\border\\s+sekarang\\b", "\\bminat\\s+dm\\b",
            "\\bminat\\s+pc\\b", "\\bminat\\s+chat\\b", "\\bklik\\s+link\\b",
            "\\bcek\\s+katalog\\b", "\\bcek\\s+bio\\b",
            "\\bcek\\s+(?:result|store|testi|testie|bukti|catalog)\\b",
            "\\bcheck\\s+(?:my\\s+|our\\s+|here\\s+)?(?:@|t\\.me/|catalog|testi|proof|result|vouch)\\b",
            "\\bdm\\s+for\\s+order\\b", "\\bchat\\s+me\\b", "\\btext\\s+me\\b",
            "\\breach\\s+me(?:\\s+out)?\\b", "\\bhit\\s+me(?:\\s+up)?\\b", "\\bhit\\s+@",
            "\\bsent[\\-\\s]+letter\\b", "\\bkindly\\s+(?:hmu|check|contact)\\b",
            "\\blirik\\s+yo\\s+@", "\\bcontact\\s+@", "\\bcp\\s+@",
            "\\bjoin\\s+(?:sini|gc|ch|grup)\\b", "\\bburuan\\s+join\\b",
            "\\byuk\\s+(?:join|gabung)\\b", "\\bhmu\\b", "\\blangsung\\s+order\\b",
            "\\bgas\\s+order\\b", "\\border\\s+(?:via|di|ke)\\s*(?:@|https?://|t\\.me/|bot|store)\\b",
            "\\border\\s+@", "\\bdm\\s+@"
    };

    private static final Pattern PRICE_PATTERN = Pattern.compile("(?:rp\\.?\\s*\\d[\\d.,]*|\\b\\d+(?:[.,]\\d+)?\\s*(?:k|rb|ribu|jt|juta)\\b)", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK_PATTERN = Pattern.compile("(?:https?://\\S+|t\\.me/\\S+|wa\\.me/\\S+|bit\\.ly/\\S+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern REAL_HANDLE_PATTERN = Pattern.compile("(?<!\\S)@[a-zA-Z][a-zA-Z0-9_]{3,}\\b");
    private static final Pattern BULLET_LINE_PATTERN = Pattern.compile("^\\s*(?:[•\\-*✅🔥💎⚡📌👉➤▶🔹🔸☆]|[a-zA-Z0-9]+[.)])\\s+");

    public static final class DetectionResult {
        public final boolean paidPromote;
        public final int charCount;
        public final double score;
        public final String reason;
        public final List<String> indicators;

        public DetectionResult(boolean paidPromote, int charCount, double score, String reason, List<String> indicators) {
            this.paidPromote = paidPromote;
            this.charCount = charCount;
            this.score = score;
            this.reason = reason == null ? "" : reason;
            this.indicators = indicators;
        }
    }

    private boolean hasWtbIntent(String rawText, String lowerText, String postAuthor) {
        for (String pat : WTB_INTENT_PATTERNS) {
            if ("\\bwtb\\b".equals(pat) && lowerText.contains("lapak wtb") && lowerText.contains("giveaway")) {
                continue;
            }
            if (Pattern.compile(pat).matcher(lowerText).find()) {
                return true;
            }
        }
        return MenfessPatterns.checkMenfessBuyerPrefix(rawText, postAuthor, "").flagged;
    }

    public DetectionResult classifyMessage(
            String text,
            String channelTitle,
            String postAuthor,
            int charLimit,
            boolean charLimitEnabled
    ) {
        int charLen = TextNormalizer.countPaidPromoteChars(text);
        int limit = charLimit > 0 ? charLimit : DEFAULT_WTB_MAX_LENGTH;
        String normAuthor = TextNormalizer.normalizeObfuscatedText(postAuthor, false);
        String authorLow = normAuthor.toLowerCase(Locale.ROOT);

        if (!authorLow.isEmpty()) {
            String[] badAuthors = {"paid", "promote", "iklan", "ads", "jgn reply", "jangan reply", "do not reply", "paid company", "open promo", "send wording"};
            for (String k : badAuthors) {
                if (authorLow.contains(k)) {
                    List<String> ind = new ArrayList<>();
                    ind.add("post_author:" + postAuthor);
                    return new DetectionResult(true, charLen, 10.0, "Terdeteksi PAID PROMOTE (author channel: '" + postAuthor + "', " + charLen + " char)", ind);
                }
            }
        }

        boolean isWtbSig = !authorLow.isEmpty() && (authorLow.contains("wtb") || authorLow.contains("wib") || authorLow.contains("basewib") || authorLow.contains("swalayan"));
        if (charLen == 0) {
            return new DetectionResult(false, 0, 0.0, "Pesan kosong", new ArrayList<>());
        }

        String normText = TextNormalizer.normalizeObfuscatedText(text, true);
        String lowerText = normText.toLowerCase(Locale.ROOT);

        MenfessPatterns.CheckResult notice = MenfessPatterns.checkBaseAdminOrRulesNotice(normText, normAuthor);
        if (notice.flagged) {
            List<String> ind = new ArrayList<>();
            ind.add(notice.reason);
            return new DetectionResult(true, charLen, 10.0, "Terdeteksi PAID PROMOTE / pengumuman admin (" + notice.reason + ")", ind);
        }

        boolean hasMenfessPref = MenfessPatterns.checkMenfessBuyerPrefix(text, postAuthor, channelTitle).flagged;
        boolean hasWtbIntent = hasWtbIntent(text, lowerText, postAuthor);
        boolean buyerFramed = MenfessPatterns.hasBuyerRequestFraming(text, postAuthor, channelTitle);
        boolean sellerStore = MenfessPatterns.hasSellerStoreSignals(text);

        double score = 0.0;
        List<String> indicators = new ArrayList<>();

        List<String> promoHits = new ArrayList<>();
        for (String pat : PROMO_WORDING_PATTERNS) {
            if (!Pattern.compile(pat).matcher(lowerText).find()) continue;
            if ("\\bas\\s+seller\\b".equals(pat) && MenfessPatterns.isBuyerQualifiedWtsFalsePositive(text, "as seller", postAuthor, channelTitle)) continue;
            if (("\\bready\\s+stock\\b".equals(pat) || "\\bready\\s+stok\\b".equals(pat))
                    && MenfessPatterns.isBuyerQualifiedWtsFalsePositive(text, "ready stock", postAuthor, channelTitle)) continue;
            if ("\\bprice\\s*list\\b".equals(pat) && MenfessPatterns.isBuyerQualifiedWtsFalsePositive(text, "pricelist", postAuthor, channelTitle)) continue;
            if ("\\bjaseb\\b".equals(pat) && MenfessPatterns.isBuyerQualifiedWtsFalsePositive(text, "jaseb", postAuthor, channelTitle)) continue;
            if ("\\bgiveaway\\b".equals(pat) && Pattern.compile("\\b(?:hasil\\s+giveaway|jasa\\s+ikut\\s+giveaway|ikut\\s+giveaway)\\b").matcher(lowerText).find()) continue;
            if ("\\bpromo\\b".equals(pat) && Pattern.compile("\\bjasa\\s+(?:sebar|promote)\\b").matcher(lowerText).find() && !sellerStore) continue;
            if ("\\bhirmin\\b".equals(pat) && lowerText.contains("#bmbuy") && Pattern.compile("\\bjasa\\b").matcher(lowerText).find()) continue;
            promoHits.add(pat);
        }

        if (Pattern.compile("\\byang\\s+(?:lagi|sedang)\\s+cari\\b.*\\b(?:join\\s+sini|mampir|yuk\\s+join)\\b").matcher(lowerText).find()
                || Pattern.compile("\\b(?:jangan\\s+di\\s*skip|wait\\s+beb\\b.*\\bsini\\s+cek)\\b").matcher(lowerText).find()
                || Pattern.compile("\\badalah\\s+bot\\b").matcher(lowerText).find()
                || Pattern.compile("\\bpaid\\s+promote\\s+@").matcher(lowerText).find()) {
            promoHits.add("disguised_promo");
            hasWtbIntent = false;
            buyerFramed = false;
        }

        if (!promoHits.isEmpty()) {
            score += Math.min(3.5, 1.5 + (promoHits.size() - 1) * 0.75);
            indicators.add("promo_wording(" + promoHits.size() + ")");
        }

        List<String> ctaHits = new ArrayList<>();
        for (String pat : CTA_PATTERNS) {
            if (!Pattern.compile(pat).matcher(lowerText).find()) continue;
            if (("\\bhmu\\b".equals(pat) || "\\bhit\\s+me(?:\\s+up)?\\b".equals(pat))
                    && MenfessPatterns.isBuyerQualifiedWtsFalsePositive(text, "hmu", postAuthor, channelTitle)) continue;
            ctaHits.add(pat);
        }
        if (!ctaHits.isEmpty()) {
            score += 2.0;
            indicators.add("cta(" + ctaHits.size() + ")");
        }

        int priceCount = MenfessPatterns.countMatches(PRICE_PATTERN, lowerText);
        String[] lines = normText.split("\\R");
        int bulletLines = 0;
        for (String ln : lines) {
            if (!ln.trim().isEmpty() && BULLET_LINE_PATTERN.matcher(ln).find()) {
                bulletLines++;
            }
        }
        if (priceCount >= 2) {
            score += 2.0;
            indicators.add("pricelist(" + priceCount + " harga)");
        } else if (priceCount == 1 && !hasWtbIntent) {
            score += 1.0;
            indicators.add("price_mention");
        }
        if (bulletLines >= 3 && (priceCount >= 1 || !promoHits.isEmpty() || !ctaHits.isEmpty())) {
            score += 1.5;
            indicators.add("structured_list(" + bulletLines + " baris)");
        }

        int linkCount = MenfessPatterns.countMatches(LINK_PATTERN, normText);
        int handleCount = MenfessPatterns.countMatches(REAL_HANDLE_PATTERN, normText);
        if (linkCount > 0) {
            score += 1.5;
            indicators.add("promo_link(" + linkCount + ")");
            if (!hasWtbIntent && !hasMenfessPref && Pattern.compile("t\\.me/(?:\\+|\\w+/\\d+)").matcher(lowerText).find()) {
                score += 1.5;
                indicators.add("promo_invite_or_post_link");
            }
        }
        if (handleCount > 0 && !hasWtbIntent) {
            score += handleCount >= 2 ? 3.0 : 2.0;
            indicators.add("real_mention(" + handleCount + ")");
        } else if (handleCount >= 2 && !hasMenfessPref && sellerStore) {
            score += 2.5;
            indicators.add("multi_store_mention(" + handleCount + ")");
        } else if (handleCount > 0 && priceCount >= 1 && !buyerFramed && !hasMenfessPref) {
            score += 1.0;
            indicators.add("price_with_handle");
        }

        boolean lengthExceeded = charLimitEnabled && charLen > limit;
        if (lengthExceeded) {
            score += 1.5;
            indicators.add("length>" + limit + "(" + charLen + "c)");
        }

        boolean hasRealPromoHandles = handleCount > 0 && (!hasWtbIntent || (handleCount >= 2 && sellerStore));
        if (isWtbSig && !hasRealPromoHandles && score < 5.5 && !(lengthExceeded && score >= 4.5)) {
            return new DetectionResult(false, charLen, score, "WTB Normal (author signature: '" + postAuthor + "')", indicators);
        }
        if (hasWtbIntent && score < 4.0 && !sellerStore) {
            return new DetectionResult(false, charLen, score, "WTB Normal (" + charLen + " char)", indicators);
        }
        if (score >= 3.0) {
            return new DetectionResult(true, charLen, score, "Terdeteksi PAID PROMOTE (skor " + String.format(Locale.US, "%.1f", score) + "): " + String.join(", ", indicators), indicators);
        }
        return new DetectionResult(false, charLen, score, "Pesan Normal (" + charLen + " char)", indicators);
    }
}
