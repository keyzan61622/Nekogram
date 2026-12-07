package app.nyxgram.autosend;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared menfess pattern classifiers for anti-spam, WTB buyer framing, and OOT filtering.
 */
public final class MenfessPatterns {

    private static final Pattern MENFESS_BUYER_HASHTAG_RE = Pattern.compile(
            "(?<![a-z0-9_])#(?:wtb|wtbfess|bmbuy|swabuy|maujajan)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NON_WTB_HASHTAG_RE = Pattern.compile(
            "(?<![a-z0-9_])#(?:wta|oot|curhat|currox|moots|moost|inforoblox|scammer|wtt|wtl|clovernews|rant|tanya|ask|help|fyi)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern LEADING_MONEYFESS_RE = Pattern.compile(
            "^\\s*(?:[^\\w\\s]+\\s*)?money(?:\\s*[!.]+|\\s+(?:test|need|butuh|cari|mau|mw|jasa|joki|tawarin|cv|sebut|dump|nokos|nokwa|noktel|canva|capcut|netflix|robux|stars|spotify|viu|wetv|ch|rapch|setup|bio|wd|wording|usn)\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final String[] PURE_WTB_EMOJI_PREFIXES = {
            "\uD83D\uDECD", // 🛍
            "\uD83D\uDE80", // 🚀
            "\uD83D\uDC7E", // 👾
            "\u2696",       // ⚖
            "\uD83D\uDC99", // 💙
            "\uD83C\uDF3B", // 🌻
            "\uD83D\uDCB0", // 💰
            "\uD83D\uDCBC", // 💼
            "\uD83C\uDF40"  // 🍀
    };

    private static final String[] WTB_SIGNATURES = {"wtb", "wib", "basewib", "swalayan", "wtb game"};

    private static final String[] PURE_WTB_GROUP_MARKERS = {
            "wtb", "wib", "berdagang online", "dagang fess", "moneyfess",
            "swalayan", "bmbase", "base lelang", "jasafess", "jasa fess", "zona wtb"
    };

    private static final String[] ADMIN_TRAP_PHRASES = {
            "admin mau tes pengguna bot",
            "tes pengguna bot",
            "test pengguna bot",
            "testing pengguna bot",
            "tes bot autoreply",
            "test bot autoreply",
            "cek bot autoreply",
            "cek pengguna ubot",
            "tes pengguna autoreply"
    };

    private static final Pattern STRIP_PREFIX_FOR_TEST_RE = Pattern.compile(
            "^\\s*(?:(?:#(?:wtb|bmbuy|swabuy|wtbfess|maujajan|terserah|currox|inforoblox|wta)\\b|money[!. ]+|[@.]\\w+|[^\\w\\s#])+[\\s]*)+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BARE_TEST_RE = Pattern.compile(
            "^(?:basegame\\s+)?(?:test(?:\\s+test|\\s+ombak)?|lagii?\\s+test|yesterday\\s+text\\s+tested|p+|hai+|halo+|hi+|up|bump)[.!?\\s]*$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TEST_CHATTER_RE = Pattern.compile(
            "^test\\s*[,:\\-]\\s*(?:bisa\\s+ga\\b|kok\\s+di\\s+gua\\b|ini\\s+base\\b|tele\\s+super\\b|ada\\s+yang\\s+main\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern LEADING_OOT_RE = Pattern.compile(
            "^(?:[^\\w\\s#]+\\s*)*(?:\\[\\s*oot\\s*\\]|oot\\s*[:,\\-]|oot\\s+(?:ya|dong|dulu|bentar|bntar|guys|min|kak|gaes|ges|nih|bro|sis)\\b|#oot\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SELLER_OFFER_ASK_RE = Pattern.compile(
            "(?:\\bbeli\\s+punya\\s*(?:ku|gw|aku)\\b|\\bada\\s+y(?:g|ang)\\s+mau\\s+beli\\s+(?:acc|akun)\\b|\\bpaid\\s+promote\\s+elite,\\s*ngatasi\\s+penipu\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final String[] ADMIN_NOTICE_PHRASES = {
            "before send your menfess", "back on shift", "away from shift", "the whistle sounds",
            "curtain call", "amidst a heavy heart", "we must bid farewell", "that's a wrap from",
            "bye-bye monies", "by-bye monies", "sekian shift dari", "lets open midnight",
            "fess sudah open", "is officially open", "sudah bisa mengirimkan pesan wtb melalui bot",
            "merupakan channel base dagang", "pemberitahuan penting untuk promosi",
            "ketentuan rules channel", "semua setup dan keterangan rules",
            "untuk yang mau send menfess dapat langsung", "menfess yang tidak terkirim berarti melanggar rules",
            "janlup baca rules", "reminder untuk selalu menaati rules", "sebelum open bisa dibaca lagi rules",
            "cek kembali rules yang ada di", "rules yg wajib ditaati", "rules yang wajib ditaati",
            "tambahan rules untuk seller", "mohon perhatiannya sebentar untuk beberapa pengumuman rules",
            "memberitahu rules baru yang akan berlaku", "send menfess @", "send menfess wtb @",
            "send your menfess through @", "send your menfess via @", "please remember to include the trigger",
            "dimohon jangan jbjb menggunakan akun rp", "hohoo, let's goo jajan clovers",
            "baca dan pahami (", "promosi store harian", "format promosi", "di comset ini",
            "di comset  ini", "alangkah baiknya baca rules dengan benar", "yuk open via @",
            "kembali membuka slot open paid promote", "open sama niraya", "open bersama claire",
            "yuk open bersama ley", "open bareng lingling", "open dengan digo", "let's open with sydai",
            "it's time to open mon", "open spesial sesi", "temenin grevnjr", "helllo afies",
            "hello afies, how are you", "monies yuk send menfess", "tapi jangan lupa trigger pas send menfess",
            "aturan main / rules base", "kembaaali lagii bersamaaa", "yoo yooo waccup hi-ho",
            "free rules pp untuk", "bingung gimana cara ordernya, hubungi @", "giveaway teleprem",
            "yuk gabung ke @"
    };

    private static final String[] SPAMBOT_NOTICE_PHRASES = {
            "i'm very sorry that you had to contact me",
            "some actions can trigger a harsh response"
    };

    private static final Pattern BUYER_FRAMING_RE = Pattern.compile(
            "\\b(?:wtb|cari|dicari|nyari|butuh|bth|need|mau|mw|tawarin|adakah|ada\\s+ga|ada\\s+gak|ada\\s+yg|ada\\s+yang|"
                    + "sebut\\s+(?:pl|price|harga|fee)|sbut\\s+(?:pl|fee)|sbt\\s+harga|drop\\s+(?:pl|price|fee|result)|hintp|hint\\s+price|"
                    + "jasa|joki|joktug|jaspay|t\\.?\\s*u)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern REAL_HANDLE_RE = Pattern.compile("(?<!\\S)@[a-zA-Z][a-zA-Z0-9_]{3,}\\b");
    private static final Pattern LINK_RE = Pattern.compile("(?:https?://\\S+|t\\.me/\\S+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PRICE_RE = Pattern.compile("(?:rp\\.?\\s*\\d[\\d.,]*|\\b\\d+(?:[.,]\\d+)?\\s*(?:k|rb|ribu|jt|juta)\\b)", Pattern.CASE_INSENSITIVE);

    private static final Pattern STORE_SIGNAL_RE = Pattern.compile(
            "(?:\\b(?:(?<!drop\\s)(?<!send\\s)(?<!kirim\\s)(?<!minta\\s)testi(?:moni|e)?\\s*(?:on|at|in|:|@|t\\.me)|"
                    + "(?<!drop\\s)(?<!send\\s)proofs?\\s*(?:on|at|in|:|@|t\\.me)|"
                    + "catalogue?\\s*[:@]|katalog\\s*[:@]|pricelist\\s*[:@]|user\\s*b[o0]t|"
                    + "text\\s+me\\s*:|sent[\\-\\s]+letter|lirik\\s+yo\\s+@|cek\\s+result\\s+@|avail\\s+acc\\s+buyer)\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NON_WTB_CHATTER_RE = Pattern.compile(
            "\\b(?:available\\s+in\\s+app\\s+store|testflight\\s+slots|penipuuuu|"
                    + "hati\\s*(?:2|-?\\s*hati)\\s+dia\\s+scammer|ganti\\s+usnmulu\\s+penipu|tandainnn|"
                    + "liat\\s+rules|artinya\\s+apa\\s+ya|day\\s+1\\s+jualan|saran\\s+game\\s+dong|"
                    + "mau\\s+jual\\s+app\\s+prem|ambil\\s+skin\\b.*\\b(?:kah|kuh)\\??\\s*atau|"
                    + "info\\s+yang\\s+mau\\s+beli\\b.*\\b(?:avail|kasi\\s+harga)|"
                    + "guys\\s+please\\s+dong\\s+sebelum\\s+kalian\\s+rep|gedeg\\s+banget\\s+sama\\s+seller|"
                    + "gw\\s+bikin\\s+wd\\s+promosi\\s+sendiri|just\\s+info,\\s*jgn\\s+mau\\s+ada\\s+yg\\s+lat|"
                    + "avail\\s+acc\\s+buyer)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern HIRING_ADMIN_RE = Pattern.compile(
            "\\b(?:need\\s+admin|butuh\\s+admin|need\\s+inti|hiring\\s+admin|ada\\s+yg\\s+mau\\s+jd\\s+admin|"
                    + "gantiin\\s+gua\\s+as\\s+own\\s+ress|hirmin)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BUYER_JUAL_ASK_RE = Pattern.compile(
            "\\b(?:ada\\s+y(?:g|ang)|adakah\\s+y(?:g|ang)|infokan\\s+y(?:g|ang)|info\\s+y(?:g|ang)|siapa\\s+y(?:g|ang)|y(?:g|ang))\\s+jual(?:\\s+akun)?\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BUYER_AS_SELLER_RE = Pattern.compile(
            "\\b(?:as\\s+(?:seller|s)\\s+(?:only|aja|pls|plis|ya)|fast\\s+as\\s+(?:seller|s)|y(?:g|ang)\\s+as\\s+(?:seller|s)|tolong\\s+as\\s+(?:seller|s))\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SOCIAL_OOT_SEEK_RE = Pattern.compile(
            "\\b(?:cari\\s+(?:temen|teman|pacar|doi|crush|duo|trio|mabar|moots|mutual|kawan|sahabat|bestie|cp)\\b|"
                    + "butuh\\s+(?:temen|teman|pacar|saran|pendapat|masukan|hiburan|peluk)\\b|"
                    + "need\\s+(?:temen|teman|moots|mutual|mabar|pacar|saran)\\b|"
                    + "ada\\s+y(?:g|ang)\\s+(?:tau\\s+cara|tau\\s+kenapa|pernah\\s+ngalamin|ngerti\\s+kenapa|mau\\s+moots|mau\\s+mutual)\\b|"
                    + "mau\\s+(?:nanya|tanya|curhat|cerita)\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EXPLICIT_COMMERCE_CUE_RE = Pattern.compile(
            "(?:#(?:wtb|bmbuy|swabuy|wtbfess|maujajan)\\b|"
                    + "\\b(?:wtb|jasa|joki|joktug|jaspay|jasdit|jastip|hintp|hint\\s+price|"
                    + "sebut\\s+(?:pl|price|harga|fee)|sbut\\s+(?:pl|fee)|sbt\\s+harga|drop\\s+(?:pl|price|fee)|"
                    + "send\\s+(?:pl|price|fee|catalog|katalog)|as\\s+(?:seller|s)|tawarin|bayarin|pricelist|budget)\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private MenfessPatterns() {
    }

    public static final class CheckResult {
        public final boolean flagged;
        public final String reason;

        public CheckResult(boolean flagged, String reason) {
            this.flagged = flagged;
            this.reason = reason == null ? "" : reason;
        }

        public static CheckResult ok() {
            return new CheckResult(false, "");
        }

        public static CheckResult hit(String reason) {
            return new CheckResult(true, reason);
        }
    }

    public static CheckResult checkAdminTestOrBareTest(String text) {
        String norm = TextNormalizer.normalizeObfuscatedText(text, false);
        if (norm.isEmpty()) return CheckResult.ok();
        String low = norm.toLowerCase(Locale.ROOT);
        for (String phrase : ADMIN_TRAP_PHRASES) {
            if (low.contains(phrase)) {
                return CheckResult.hit("admin_test_trap:" + phrase);
            }
        }
        String remainder = STRIP_PREFIX_FOR_TEST_RE.matcher(low).replaceFirst("").trim();
        if (!remainder.isEmpty() && (BARE_TEST_RE.matcher(remainder).matches() || TEST_CHATTER_RE.matcher(remainder).find())) {
            return CheckResult.hit("bare_test:" + remainder.substring(0, Math.min(32, remainder.length())));
        }
        if (BARE_TEST_RE.matcher(low).matches()) {
            return CheckResult.hit("bare_test:" + low.substring(0, Math.min(32, low.length())));
        }
        return CheckResult.ok();
    }

    public static CheckResult checkBaseAdminOrRulesNotice(String text, String postAuthor) {
        String norm = TextNormalizer.normalizeObfuscatedText(text, false);
        String low = norm.toLowerCase(Locale.ROOT);
        String sigLow = TextNormalizer.normalizeObfuscatedText(postAuthor, false).toLowerCase(Locale.ROOT);
        if (!sigLow.isEmpty() && (sigLow.contains("as seller") || sigLow.contains("paid company") || sigLow.contains("open promo") || sigLow.contains("send wording"))) {
            return CheckResult.hit("admin_or_seller_sig:" + postAuthor);
        }
        if (low.isEmpty()) return CheckResult.ok();
        if (low.contains("#clovernews") || low.contains("#paidpromote")) {
            return CheckResult.hit("channel_tag_notice");
        }
        if (low.contains("larangan") && (low.contains("spam/oot") || low.contains("wtb lebih dari"))) {
            return CheckResult.hit("base_rules_larangan");
        }
        for (String phrase : ADMIN_NOTICE_PHRASES) {
            if (low.contains(phrase)) {
                return CheckResult.hit("base_admin_notice:" + phrase);
            }
        }
        for (String phrase : SPAMBOT_NOTICE_PHRASES) {
            if (low.contains(phrase)) {
                return CheckResult.hit("telegram_spambot_notice");
            }
        }
        return CheckResult.ok();
    }

    public static boolean hasMenfessBuyerEmojiPrefix(String rawText) {
        if (rawText == null) return false;
        String stripped = rawText.stripLeading();
        if (stripped.isEmpty()) return false;
        for (String prefix : PURE_WTB_EMOJI_PREFIXES) {
            if (stripped.startsWith(prefix)) return true;
        }
        // Technologist emoji 👨‍💻
        return stripped.startsWith("\uD83D\uDC68") && stripped.substring(0, Math.min(6, stripped.length())).contains("\uD83D\uDCBB");
    }

    public static CheckResult checkMenfessBuyerPrefix(String text, String postAuthor, String groupTitle) {
        if (text == null || text.trim().isEmpty()) return CheckResult.ok();
        if (checkAdminTestOrBareTest(text).flagged) return CheckResult.ok();
        if (checkBaseAdminOrRulesNotice(text, postAuthor).flagged) return CheckResult.ok();

        String low = TextNormalizer.normalizeObfuscatedText(text, false).toLowerCase(Locale.ROOT);
        String normAuthor = TextNormalizer.normalizeObfuscatedText(postAuthor, false).toLowerCase(Locale.ROOT);
        String normGroup = TextNormalizer.normalizeObfuscatedText(groupTitle, false).toLowerCase(Locale.ROOT);

        Matcher mTag = MENFESS_BUYER_HASHTAG_RE.matcher(low);
        if (mTag.find() && !low.contains("di comset")) {
            return CheckResult.hit("tag:" + mTag.group(0));
        }
        if (LEADING_MONEYFESS_RE.matcher(low).find()) {
            return CheckResult.hit("prefix:money");
        }
        if (!normAuthor.isEmpty()) {
            for (String sig : WTB_SIGNATURES) {
                if (normAuthor.contains(sig)) return CheckResult.hit("post_author:" + postAuthor);
            }
        }
        if (hasMenfessBuyerEmojiPrefix(text)) {
            return CheckResult.hit("prefix:wtb_emoji");
        }
        boolean isChatTitle = normGroup.contains("chat") || normGroup.matches(".*\\bcs\\b.*");
        if (!normGroup.isEmpty() && !isChatTitle) {
            for (String marker : PURE_WTB_GROUP_MARKERS) {
                if (normGroup.contains(marker)) return CheckResult.hit("base_wtb:" + groupTitle);
            }
        }
        return CheckResult.ok();
    }

    public static boolean hasBuyerRequestFraming(String text, String postAuthor, String groupTitle) {
        String low = TextNormalizer.normalizeObfuscatedText(text, false).toLowerCase(Locale.ROOT);
        if (low.isEmpty()) return false;
        if (checkMenfessBuyerPrefix(text, postAuthor, groupTitle).flagged) return true;
        return BUYER_FRAMING_RE.matcher(low).find();
    }

    public static boolean hasSellerStoreSignals(String text) {
        String norm = TextNormalizer.normalizeObfuscatedText(text, true);
        String low = norm.toLowerCase(Locale.ROOT);
        if (low.isEmpty()) return false;

        int realHandles = countMatches(REAL_HANDLE_RE, norm);
        int links = countMatches(LINK_RE, norm);
        int prices = countMatches(PRICE_RE, low);

        if (realHandles >= 2 && !Pattern.compile("#(?:bmbuy|swabuy|wtbfess|wtb)\\b").matcher(low).find()) {
            return true;
        }
        if (prices >= 2 && (realHandles > 0 || links > 0 || low.contains("start") || low.contains("ready"))) {
            if (!Pattern.compile("\\b(?:diatas\\s+ini\\s+do\\s+not\\s+reply|start\\s+\\d+(?:[.,]\\d+)?k\\s+or\\b)").matcher(low).find()) {
                return true;
            }
        }
        return STORE_SIGNAL_RE.matcher(low).find();
    }

    public static CheckResult checkNonWtbTagOrChatter(String text) {
        String norm = TextNormalizer.normalizeObfuscatedText(text, false);
        String low = norm.toLowerCase(Locale.ROOT);
        if (low.isEmpty()) return CheckResult.ok();

        String normLines = TextNormalizer.normalizeObfuscatedText(text, true);
        String firstLine = normLines.isEmpty() ? "" : normLines.split("\\R", 2)[0].toLowerCase(Locale.ROOT);
        boolean hasBuyTag = MENFESS_BUYER_HASHTAG_RE.matcher(low).find();

        if (!hasBuyTag) {
            if (NON_WTB_HASHTAG_RE.matcher(firstLine).find() || NON_WTB_HASHTAG_RE.matcher(low).find()) {
                return CheckResult.hit("tag_non_wtb");
            }
            if (Pattern.compile("^(?:[^\\w\\s]+\\s*)*wta(?:\\s+dong\\b|\\s*,\\s*)").matcher(firstLine).find()) {
                return CheckResult.hit("leading_wta");
            }
        }
        if (HIRING_ADMIN_RE.matcher(low).find()) {
            if (!(hasBuyTag && low.contains("jasa")) || low.contains("#juraganhirmin")) {
                return CheckResult.hit("hiring_admin_or_ress");
            }
        }
        if (Pattern.compile("\\b(?:anti-spam\\s+system|kronologi\\s*:)\\b").matcher(low).find() && !hasBuyTag) {
            return CheckResult.hit("scam_or_limit_report");
        }
        if (low.contains("hati2 sama ni org") || low.contains("hati-hati sama ni org") || low.contains("hati hati sama ni org")) {
            return CheckResult.hit("scam_callout");
        }
        if (Pattern.compile("\\bbaca\\s+rules\\b").matcher(low).find() && !hasBuyTag
                && !Pattern.compile("\\b(?:arahin|arahkan|acc\\s+|akun\\s+|wtb)\\b").matcher(low).find()) {
            return CheckResult.hit("non_wtb_chatter");
        }
        if (NON_WTB_CHATTER_RE.matcher(low).find() && !Pattern.compile("\\b(?:wtb|tawarin)\\b").matcher(low).find()) {
            return CheckResult.hit("non_wtb_chatter");
        }
        if (Pattern.compile("\\bapa\\s+itu\\s+maker\\b").matcher(low).find()) {
            return CheckResult.hit("non_wtb_chatter");
        }
        if (low.contains("#oot") && !Pattern.compile("\\b(?:jgn|jangan|no|yg|yang|kalo|kl|kalau)\\s+oot\\b").matcher(low).find()) {
            return CheckResult.hit("tag_oot");
        }
        if (LEADING_OOT_RE.matcher(firstLine).find() && !Pattern.compile("\\b(?:jgn|jangan|no|yg|yang)\\s+oot\\b").matcher(low).find()) {
            return CheckResult.hit("leading_oot");
        }
        if (SELLER_OFFER_ASK_RE.matcher(low).find() && !hasBuyTag) {
            return CheckResult.hit("seller_offer_or_meta_complaint");
        }
        return CheckResult.ok();
    }

    public static CheckResult checkOotForSerbaSerbi(String text, String postAuthor, String groupTitle) {
        if (text == null || text.trim().isEmpty()) {
            return CheckResult.hit("empty");
        }
        CheckResult nonWtb = checkNonWtbTagOrChatter(text);
        if (nonWtb.flagged) {
            return nonWtb;
        }
        String low = TextNormalizer.normalizeObfuscatedText(text, false).toLowerCase(Locale.ROOT);
        String lowGroup = TextNormalizer.normalizeObfuscatedText(groupTitle, false).toLowerCase(Locale.ROOT);

        if (SOCIAL_OOT_SEEK_RE.matcher(low).find() && !EXPLICIT_COMMERCE_CUE_RE.matcher(low).find()) {
            return CheckResult.hit("oot_social_or_question");
        }
        boolean isDiscussion = lowGroup.contains("chat") || lowGroup.contains("tfies") || lowGroup.contains("diskusi") || lowGroup.contains("tipes");
        if (isDiscussion) {
            boolean prefOk = checkMenfessBuyerPrefix(text, postAuthor, "").flagged;
            if (!prefOk && !EXPLICIT_COMMERCE_CUE_RE.matcher(low).find()) {
                return CheckResult.hit("oot_discussion_chatter");
            }
        }
        return CheckResult.ok();
    }

    public static boolean isBuyerQualifiedWtsFalsePositive(String text, String marker, String postAuthor, String groupTitle) {
        String low = TextNormalizer.normalizeObfuscatedText(text, false).toLowerCase(Locale.ROOT);
        String m = marker == null ? "" : marker.toLowerCase(Locale.ROOT).trim();
        boolean buyerFramed = hasBuyerRequestFraming(text, postAuthor, groupTitle);
        boolean sellerStore = hasSellerStoreSignals(text);

        if ("jual".equals(m) || "jual akun".equals(m)) {
            return BUYER_JUAL_ASK_RE.matcher(low).find() && !sellerStore;
        }
        if ("as seller".equals(m)) {
            if (sellerStore) return false;
            if (BUYER_AS_SELLER_RE.matcher(low).find()) return true;
            return buyerFramed && !Pattern.compile("\\b(?:hit\\s+@|hmu\\s+@|reach\\s+me|text\\s+me|t\\.me/)\\b").matcher(low).find();
        }
        if ("fs".equals(m)) {
            boolean looksLikeNokosSeller = Pattern.compile("\\b(?:ready\\s+banyak|trx\\s+diress|fsa\\b|fs\\s+(?:sba|sbi)\\b.*\\d+(?:[.,]\\d+)?k)").matcher(low).find()
                    || (low.contains("@") && Pattern.compile("\\d+(?:[.,]\\d+)?k").matcher(low).find() && !buyerFramed);
            if (looksLikeNokosSeller) return false;
            return buyerFramed && !sellerStore && Pattern.compile("\\b(?:noktel|nokos|t\\.?\\s*u|hintp|id\\s*\\d+)\\b").matcher(low).find();
        }
        if ("hmu".equals(m) || "hit me up".equals(m)) {
            if (sellerStore) return false;
            if (Pattern.compile("(?:\"hmu\\b|\\bhmu\\s+(?:seller\\s+only|only)\\b|\\bno\\s+rules\\b.*\\bhmu\\b)").matcher(low).find()
                    || Pattern.compile("^(?:[^\\w\\s]+\\s*)*wtb\\b").matcher(low).find()) {
                return true;
            }
            return buyerFramed && !Pattern.compile("\\b(?:ready\\s+stock|start\\s+\\d|pricelist:|testi\\s*@|proof\\s*@)\\b").matcher(low).find();
        }
        if ("pricelist".equals(m) || "price list".equals(m)) {
            if (sellerStore) return false;
            return Pattern.compile("\\b(?:sebut|drop|send|kasih|minta)\\s+(?:price\\s*list|pl)\\b").matcher(low).find()
                    || (buyerFramed && !Pattern.compile("\\bprice\\s*list\\s*:").matcher(low).find());
        }
        if ("ready stock".equals(m)) {
            return buyerFramed && !sellerStore && !Pattern.compile("\\b(?:ready\\s+stock\\s*[:\\-]|order\\s+@)\\b").matcher(low).find();
        }
        if ("jaseb".equals(m)) {
            if (sellerStore) return false;
            return Pattern.compile("\\b(?:sebut\\s+pl|sebut\\s+price|sebut\\s+harga|jasa\\s+sebar|tawarin|butuh|cari|mau|need)\\b").matcher(low).find();
        }
        return false;
    }

    public static int countMatches(Pattern pattern, String input) {
        if (input == null || input.isEmpty()) return 0;
        Matcher m = pattern.matcher(input);
        int c = 0;
        while (m.find()) c++;
        return c;
    }
}
