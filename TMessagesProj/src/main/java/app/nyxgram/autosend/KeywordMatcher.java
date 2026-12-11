package app.nyxgram.autosend;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * WTBS Keyword Detection Engine: WTB intent validation, WTS rejection, positive/negative matching, and template rendering.
 */
public final class KeywordMatcher {

    private static final String[] DEFAULT_WTB_INTENTS = {
            "wtb", "cari", "dicari", "nyari", "mencari", "butuh", "dibutuhkan", "bth",
            "beli", "dibeli", "mau beli", "mw beli", "pengen beli", "adakah", "ada kah",
            "ada ga", "ada gak", "ada yg", "ada yang", "ada seller", "ready kah", "ready ga",
            "ready gak", "ada yg ready", "ada yang ready", "spill", "spill seller", "rekomen seller",
            "info seller", "info yang jual", "info yg jual", "looking for", "need", "want to buy",
            "wtb akun", "tampung", "siap tampung", "ada stok", "ada stock", "tawarin",
            "t.u", "t. u", "sebut pl", "sebut harga", "sebut price", "sebut fee",
            "sbut pl", "sbut fee", "sbt harga", "drop pl", "drop price", "drop fee",
            "send pl", "send price", "send fee", "hintp", "hint price",
            "joktug", "jaspay", "jasdit", "jastip"
    };

    private static final String[] DEFAULT_WTS_MARKERS = {
            "wts", "for sale", "fs", "jual santai", "dijual", "ready stock",
            "open order", "promo hari ini", "jual akun", "jual", "jaseb otomatis",
            "bot auto order", "as seller", "hit me up", "reach me out", "hmu",
            "tersedia aplikasi lain", "price list", "pricelist", "minat dm",
            "order bot", "auto order", "jaseb", "open jasa"
    };

    private static final String[] STRONG_SELLER_MARKERS = {
            "as seller", "hit me up", "reach me out", "hmu", "jaseb",
            "bot auto order", "auto order", "price list", "pricelist",
            "open order", "wts", "for sale", "promo hari ini"
    };

    private static final Pattern NEED_RE = Pattern.compile("(?<!don't\\s)(?<!doesn't\\s)(?<!didn't\\s)(?<!no\\s)(?<!not\\s)(?<!you\\s)\\bneed\\b(?!\\s+(?:to|your\\s+help)\\b)");
    private static final Pattern TU_RE = Pattern.compile("(?<!di\\s)\\bt\\.?\\s*u\\b(?!\\s+in\\b)");
    private static final Pattern REPORTED_DIALOGUE = Pattern.compile(
            "(?im)^[ \\t]*(?:buyer|pembeli|seller|penjual)[ \\t]*:[ \\t]*[^\\n]+"
                    + "|\\b(?:buyer|pembeli|seller|penjual|cust|customer|doi|dia|katanya)\\s+"
                    + "(?:bilang|blg|chat|nanya|tanya|nulis|ketik|minta)\\s*[:\\-]?\\s*"
                    + "(?:\"[^\"\\n]{3,220}\"|'[^'\\n]{3,220}')"
    );
    private static final Pattern CLOSED_REQUEST = Pattern.compile(
            "\\b(?:(?:request|pesanan|order|pencarian)\\s+(?:(?:sudah|udah|udh)\\s+)?(?:ditutup|selesai|kelar|beres)"
                    + "|jangan\\s+kirim\\s+penawaran\\s+lagi"
                    + "|(?:ga|gak|nggak|tidak)\\s+lanjut\\s+(?:beli|order|booking)"
                    + "|(?:udah|sudah|udh)\\s+(?:dapet|dapat|dpt)(?:[ \\t]+(?:ya|kok|makasih|terima kasih))*"
                    + "(?=[.!]*[ \\t]*$))\\b",
            Pattern.CASE_INSENSITIVE
    );

    public static final class IntentCheck {
        public final boolean allowed;
        public final String info;

        public IntentCheck(boolean allowed, String info) {
            this.allowed = allowed;
            this.info = info == null ? "" : info;
        }
    }

    public IntentCheck checkWtbIntent(String text, String groupTitle, String postAuthor, boolean strictWtb) {
        return checkAuthorIntent(removeReportedDialogue(text), groupTitle, postAuthor, strictWtb);
    }

    private static String removeReportedDialogue(String text) {
        String normalized = TextNormalizer.normalizeObfuscatedText(text, true);
        return REPORTED_DIALOGUE.matcher(normalized).replaceAll(" ").trim();
    }

    private IntentCheck checkAuthorIntent(String text, String groupTitle, String postAuthor, boolean strictWtb) {
        String lowerText = text.toLowerCase(Locale.ROOT);
        String lowerGroup = TextNormalizer.normalizeObfuscatedText(groupTitle, false).toLowerCase(Locale.ROOT);
        String lowerAuthor = TextNormalizer.normalizeObfuscatedText(postAuthor, false).toLowerCase(Locale.ROOT);

        if (lowerText.isEmpty()) {
            return new IntentCheck(false, "Pesan kosong");
        }
        if (CLOSED_REQUEST.matcher(lowerText).find()) {
            return new IntentCheck(false, "Permintaan sudah ditutup");
        }

        MenfessPatterns.CheckResult testTrap = MenfessPatterns.checkAdminTestOrBareTest(text);
        if (testTrap.flagged) {
            return new IntentCheck(false, "Bukan postingan pembeli (" + testTrap.reason + ")");
        }

        MenfessPatterns.CheckResult notice = MenfessPatterns.checkBaseAdminOrRulesNotice(text, lowerAuthor);
        if (notice.flagged) {
            return new IntentCheck(false, "Pengumuman/rules base (" + notice.reason + ")");
        }

        MenfessPatterns.CheckResult nonWtb = MenfessPatterns.checkNonWtbTagOrChatter(text);
        if (nonWtb.flagged) {
            return new IntentCheck(false, "Bukan postingan WTB (" + nonWtb.reason + ")");
        }

        if (Pattern.compile("\\byang\\s+(?:lagi|sedang)\\s+cari\\b.*\\b(?:join\\s+sini|mampir|yuk\\s+join)\\b").matcher(lowerText).find()
                || (Pattern.compile("\\badalah\\s+bot\\b").matcher(lowerText).find() && !Pattern.compile("\\b(?:wtb|cari|butuh|jasa)\\b").matcher(lowerText).find())) {
            return new IntentCheck(false, "Terdeteksi sebagai promosi terselubung");
        }
        if (MenfessPatterns.hasSellerStoreSignals(text)) {
            return new IntentCheck(false, "Terdeteksi struktur toko/katalog/pricelist seller");
        }

        for (String wts : DEFAULT_WTS_MARKERS) {
            Pattern p = Pattern.compile("(?:\\b|^)" + Pattern.quote(wts) + "(?:\\b|$)");
            if (!p.matcher(lowerText).find()) continue;
            if (MenfessPatterns.isBuyerQualifiedWtsFalsePositive(text, wts, postAuthor, groupTitle)) continue;

            boolean isStrong = false;
            for (String sm : STRONG_SELLER_MARKERS) {
                if (sm.equals(wts)) {
                    isStrong = true;
                    break;
                }
            }
            if (isStrong || !lowerText.contains("wtb")) {
                return new IntentCheck(false, "Terdeteksi sebagai postingan jual (WTS): '" + wts + "'");
            }
        }

        boolean isTerserah = lowerAuthor.contains("terserah") || lowerGroup.contains("terserah") || lowerGroup.contains("tfies");
        boolean isBasegame = lowerAuthor.contains("basegame") || lowerGroup.contains("base gamee");

        if (isTerserah) {
            return checkTerserahMixedIntent(lowerText, strictWtb);
        }
        if (isBasegame) {
            return checkBasegameMixedIntent(text, lowerText, strictWtb);
        }

        MenfessPatterns.CheckResult pref = MenfessPatterns.checkMenfessBuyerPrefix(text, postAuthor, groupTitle);
        if (pref.flagged) {
            return new IntentCheck(true, pref.reason);
        }

        for (String intent : DEFAULT_WTB_INTENTS) {
            Matcher m;
            if ("need".equals(intent)) {
                m = NEED_RE.matcher(lowerText);
            } else if ("t.u".equals(intent) || "t. u".equals(intent)) {
                m = TU_RE.matcher(lowerText);
            } else {
                m = Pattern.compile("(?:\\b|^)" + Pattern.quote(intent) + "(?:\\b|$)").matcher(lowerText);
            }
            if (m.find()) {
                return new IntentCheck(true, m.group(0));
            }
        }

        if (strictWtb) {
            return new IntentCheck(false, "Tidak ditemukan indikator intensi beli (misal: wtb, cari, butuh, adakah, ready kah)");
        }
        return new IntentCheck(true, "Mode non-strict");
    }

    private IntentCheck checkTerserahMixedIntent(String lowerText, boolean strictWtb) {
        if (Pattern.compile("\\b(?:gedeg\\s+banget|guys\\s+please\\s+dong\\s+sebelum\\s+kalian\\s+rep|sebelum\\s+kalian\\s+rep\\s+wtb|mau\\s+boikot|tarot\\s+reading\\s+samaku|beri\\s+know|diganti/engga|mahal\\s+ga\\??)\\b").matcher(lowerText).find()) {
            return new IntentCheck(false, "Bukan postingan beli di base campuran (curhat/pertanyaan)");
        }
        if (Pattern.compile("\\b(?:mau\\s+tanya|tanya\\s+pendapat|kenapa\\s+|knpa\\s+|mending\\s+|tebak|apakah\\s+|kalo\\s+|kalau\\s+|emang\\s+|kakak?\\s+\\w+.*when\\s+ya|bad\\s+mood|fase\\s+muak|cut\\s+off|partner\\s+ku|bisa\\s+gasih\\s+jangan\\s+nawarin|kang\\s+rusuh|istri\\s+sah|gada\\s+yg\\s+bnr)\\b").matcher(lowerText).find()) {
            if (!Pattern.compile("(?:#wtb\\b|\\b(?:wtb|hintp|sebut\\s+fee|sbut\\s+pl|as\\s+s\\s+only|jasa\\s+test\\s+pacar|jaspay)\\b)").matcher(lowerText).find()) {
                return new IntentCheck(false, "Bukan postingan beli di base campuran (curhat/pertanyaan)");
            }
        }
        String[] shortAsks = {"wtb", "jaspay", "jasa ", "mau ", "cari", "butuh", "need", "hintp", "sebut fee", "sbut pl", "sebut pl", "as s only", "pls nd ", "via code"};
        for (String intent : shortAsks) {
            if (lowerText.contains(intent) && !Pattern.compile("\\b(?:terima|open\\s+promote|jajan\\s+start|mau\\s+boikot)\\b").matcher(lowerText).find()) {
                return new IntentCheck(true, intent.trim());
            }
        }
        if (lowerText.length() <= 75 && !lowerText.contains("?")
                && Pattern.compile("\\b(?:rush|strong|legal\\s+paid|trx\\s+on\\s+gc|udh\\s+jdi\\s+akun|nogar|paid\\s+promote)\\b").matcher(lowerText).find()) {
            return new IntentCheck(true, "buyer_terserah_short");
        }
        if (strictWtb) {
            return new IntentCheck(false, "Tidak ditemukan indikator intensi beli di base campuran");
        }
        return new IntentCheck(true, "Mode non-strict");
    }

    private IntentCheck checkBasegameMixedIntent(String rawText, String lowerText, boolean strictWtb) {
        if (Pattern.compile("\\b(?:selain\\s+kasih\\s+@|apalagi\\?|kah\\?|atau\\s+rose\\?|suka\\s+dc\\s+gasi|kok\\s+bisa\\s+ya|wajar\\s+ngga|perlu\\s+dibalas\\s+ga|berapa\\s+robux\\s+ya|ga\\s+kepake\\s+ni,\\s*siapa\\s+tau\\s+mau|ada\\s+yg\\s+mau\\s+moots|selamat\\s+(?:malam|pagi)\\s+user|timbang\\s+mau\\s+beli|kenapaa\\s+ya\\s+aku\\s+mau|open\\s+paid\\s+edit\\s+am\\s+guys|saran\\s+dong|disini\\s+ada\\s+abang|mau\\s+nanya\\s+tentang|yang\\s+ngerti\\s+rules|ada\\s+yg\\s+tau\\s+gimana)\\b").matcher(lowerText).find()) {
            if (!Pattern.compile("\\bada\\s+jasa\\s+sebar\\b").matcher(lowerText).find()) {
                return new IntentCheck(false, "Bukan postingan beli di basegame (tanya/curhat)");
            }
        }
        if (lowerText.contains("#wtb") || Pattern.compile("\\b(?:wtb|wtbs|need|jokspin|tawarin|t\\.?\\s*u|joki|jastip|jasa|bayarin|sebut\\s+fee|hintp|penipu\\s+jangan\\s+reply|jangan\\s+reply|ptpt|yg\\s+jual\\b.*\\bada\\s+ngga)\\b").matcher(lowerText).find()) {
            return new IntentCheck(true, "buyer_basegame");
        }
        if (rawText.stripLeading().startsWith("\uD83C\uDFAE") && !lowerText.contains("?")
                && Pattern.compile("(?:\\b(?:acc|akun|dm\\s+ml|robux|rbx|wdp|sl|item\\s+growtopia|token\\s+bb|mistop|paid\\s+editt?|10r\\s+dl|gig\\s+|voc\\s+samsung.*kutake|spar\\s+epep)\\b|\\d+robux\\b)").matcher(lowerText).find()) {
            return new IntentCheck(true, "prefix:basegame_wtb");
        }
        if (lowerText.contains("dpt brp") || lowerText.contains("dapat berapa") || lowerText.contains("30k") || lowerText.contains("10ribu dpt berapa")) {
            return new IntentCheck(true, "buyer_rate_ask");
        }
        if (strictWtb) {
            return new IntentCheck(false, "Tidak ditemukan indikator intensi beli di basegame");
        }
        return new IntentCheck(true, "Mode non-strict");
    }

    public static String findMatchingKeyword(String lowerText, List<String> keywords) {
        if (lowerText == null || lowerText.isEmpty() || keywords == null) {
            return null;
        }
        for (String rawKw : keywords) {
            if (rawKw == null) continue;
            String clean = TextNormalizer.normalizeObfuscatedText(rawKw, false).toLowerCase(Locale.ROOT);
            if (clean.isEmpty()) continue;
            Pattern p = Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(clean) + "(?![\\p{L}\\p{N}_])");
            if (p.matcher(lowerText).find()) {
                return clean;
            }
        }
        return null;
    }

    private static final Pattern KAK_SENDER_RE = Pattern.compile("(?i)\\b(kak|kakak)\\s+\\{sender\\}");

    private String renderTemplate(AutoSendModels.AutoSendRule rule, String senderName) {
        String cleanSender = senderName == null ? "" : senderName.trim();
        String template = (rule.replyTemplate != null && !rule.replyTemplate.trim().isEmpty())
                ? rule.replyTemplate
                : "Halo {sender}, saya menyediakan {product_name}. Silakan DM ya.";
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.US);
        String formattedPrice = "Rp " + nf.format(Math.round(rule.productPrice)).replace(",", ".");
        String rendered;
        if (cleanSender.isEmpty()) {
            rendered = KAK_SENDER_RE.matcher(template).replaceAll("$1").replace("{sender}", "Kak");
        } else {
            rendered = template.replace("{sender}", cleanSender);
        }
        return rendered
                .replace("{product_name}", rule.name)
                .replace("{product}", rule.name)
                .replace("{price}", formattedPrice)
                .replaceAll("[ \\t]{2,}", " ")
                .trim();
    }

    public AutoSendModels.MatchResult matchMessage(
            String messageText,
            List<AutoSendModels.AutoSendRule> rules,
            String senderName,
            String groupTitle,
            String postAuthor,
            boolean strictWtb
    ) {
        if (messageText == null || messageText.trim().isEmpty()) {
            return AutoSendModels.MatchResult.noMatch("Pesan kosong");
        }
        if (rules == null || rules.isEmpty()) {
            return AutoSendModels.MatchResult.noMatch("Belum ada aturan keyword aktif");
        }

        String cleanText = messageText.trim();
        String authorText = removeReportedDialogue(cleanText);
        String lowerAuthorText = TextNormalizer.normalizeObfuscatedText(authorText, false).toLowerCase(Locale.ROOT);
        String lowerFullText = TextNormalizer.normalizeObfuscatedText(cleanText, false).toLowerCase(Locale.ROOT);

        IntentCheck intent = checkAuthorIntent(authorText, groupTitle, postAuthor, strictWtb);
        if (!intent.allowed) {
            return AutoSendModels.MatchResult.noMatch("Pesan diabaikan: " + intent.info);
        }

        List<AutoSendModels.AutoSendRule> ordered = new ArrayList<>(rules);
        ordered.sort(Comparator.comparing(r -> r.matchAllWtb));

        MenfessPatterns.CheckResult ootCache = null;

        for (AutoSendModels.AutoSendRule rule : ordered) {
            if (rule == null || !rule.enabled) continue;

            if (findMatchingKeyword(lowerFullText, rule.negativeKeywords) != null) {
                continue;
            }

            if (rule.matchAllWtb) {
                if (ootCache == null) {
                    ootCache = MenfessPatterns.checkOotForSerbaSerbi(authorText, postAuthor, groupTitle);
                }
                if (ootCache.flagged) {
                    continue;
                }
                String reason = "Mode Serba-Serbi untuk '" + rule.name + "'. Intensi: '" + intent.info + "'";
                return new AutoSendModels.MatchResult(true, rule, "SERBA_SERBI", reason, renderTemplate(rule, senderName));
            }

            String matchedPositive = findMatchingKeyword(lowerAuthorText, rule.positiveKeywords);
            if (matchedPositive != null) {
                String reason = "Cocok keyword '" + matchedPositive + "' (" + rule.name + "), intensi '" + intent.info + "'";
                return new AutoSendModels.MatchResult(true, rule, matchedPositive, reason, renderTemplate(rule, senderName));
            }
        }

        if (ootCache != null && ootCache.flagged) {
            return AutoSendModels.MatchResult.noMatch("Pesan diabaikan (Anti-OOT Serba-Serbi): " + ootCache.reason);
        }

        return AutoSendModels.MatchResult.noMatch("Tidak ada keyword yang cocok");
    }
}
