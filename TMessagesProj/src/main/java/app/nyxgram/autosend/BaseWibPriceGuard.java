package app.nyxgram.autosend;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates outgoing reply text against @BASEWIB minimum price rules to prevent group mutes.
 */
public final class BaseWibPriceGuard {

    private static final Set<Long> DEFAULT_BASEWIB_IDS = new HashSet<>(Arrays.asList(
            -1001611324665L, -1611324665L,
            -1002872778080L, -2872778080L
    ));

    private static final Pattern NON_BASEWIB_SHIELD_RE = Pattern.compile(
            "\\b(?:netflix|netf|robux|rbx|visend|vipluss?|roblox|heartopia|canva|chatgpt|gpt\\+?|gpt\\s*go|"
                    + "capcut|alight\\s*motion|paspres|pasang\\s*preset|preset\\s*am|spotify|youtube|yt\\s*prem|"
                    + "disney|viu|wetv|vidio|iqiyi|mobile\\s*legends?|free\\s*fire|valorant|genshin|honkai|"
                    + "star\\s*rail|brawl\\s*stars?|gamepass|diamond|mlbb|pubg|minecraft|zoom|scribd|grammarly)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern URL_RE = Pattern.compile("(?:https?://\\S+|(?:t|telegram)\\.me/\\S+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern MENTION_RE = Pattern.compile("@[A-Za-z0-9_]{3,}");
    private static final Pattern TIME_AND_247_RE = Pattern.compile("\\b24/7\\b|\\b\\d{1,2}[:.]\\d{2}\\s*(?:wib|wita|wit)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern RESOLUTION_RE = Pattern.compile("\\b(?:144|240|360|480|720|1080|2160)p\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PLAN_USER_RE = Pattern.compile("\\b\\d+p\\d+u\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern NON_PRICE_SPEC_RE = Pattern.compile(
            "\\b\\d+(?:[.,]\\d+)?(?:\\s*(?:-|—|–|s/?d|to)\\s*\\d+(?:[.,]\\d+)?)?\\s*"
                    + "(?:rbux|robux|r\\b(?=\\s*/)|c\\b|char\\w*|karakter|items?|item|wordings?|slides?|slide|kata|proofs?|proof|vouch|testi\\w*|bignom|rnk)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MONEY_RE = Pattern.compile(
            "(?<plus>\\+\\s*)?(?:rp\\.?\\s*)?(?<num>\\d+(?:[.,]\\d+)?)\\s*(?<unit>jt|juta|k|rb|ribu)?\\b"
                    + "(?!\\s*(?:s\\b|stars?\\b|p\\b|b\\b|bln\\b|bulan\\b|m\\b|th\\b|thn\\b|tahun\\b|y\\b|d\\b|day\\b|hari\\b|x\\b|slot|items?|slide|kata|r\\b|u\\b|%))",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern PERAK_RE = Pattern.compile("(?<![A-Za-z0-9_])(\\d+(?:[.,]\\d+)?)\\s*p(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
    private static final Pattern STARS_LEFT_RE = Pattern.compile("\\b(?<qty>\\d+)\\s*(?:s|stars?)\\s*(?:/|:|=|-|\\s)\\s*(?:rp\\.?\\s*)?(?<num>\\d+(?:[.,]\\d+)?)\\s*(?<unit>k|rb|ribu)?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern STARS_RIGHT_RE = Pattern.compile("(?:rp\\.?\\s*)?(?<num>\\d+(?:[.,]\\d+)?)\\s*(?<unit>k|rb|ribu)?\\s*/\\s*(?<qty>\\d+)\\s*(?:s|stars?)\\b", Pattern.CASE_INSENSITIVE);

    private BaseWibPriceGuard() {
    }

    public static final class PriceViolation {
        public final String category;
        public final String ruleLabel;
        public final String foundDisplay;
        public final String minDisplay;

        public PriceViolation(String category, String ruleLabel, String foundDisplay, String minDisplay) {
            this.category = category;
            this.ruleLabel = ruleLabel;
            this.foundDisplay = foundDisplay;
            this.minDisplay = minDisplay;
        }
    }

    public static final class ValidationResult {
        public final boolean valid;
        public final List<PriceViolation> violations;

        public ValidationResult(boolean valid, List<PriceViolation> violations) {
            this.valid = valid;
            this.violations = violations;
        }

        public String shortReason() {
            if (violations == null || violations.isEmpty()) return "";
            PriceViolation v = violations.get(0);
            return v.ruleLabel + ": " + v.foundDisplay + " < minimal " + v.minDisplay;
        }
    }

    private static final class MoneyMention {
        final int amount;
        final boolean isPlus;
        final int start;
        final int end;

        MoneyMention(int amount, boolean isPlus, int start, int end) {
            this.amount = amount;
            this.isPlus = isPlus;
            this.start = start;
            this.end = end;
        }
    }

    public static boolean isBasewibGroup(long groupId, String groupTitle, String groupUsername) {
        String unameNorm = TextNormalizer.normalizeAlnum(groupUsername);
        String titleNorm = TextNormalizer.normalizeAlnum(groupTitle);
        if ("basewtb".equals(unameNorm) || ("basewtb".equals(titleNorm) && !titleNorm.contains("basewib"))) {
            return false;
        }
        if (unameNorm.contains("basewib") || titleNorm.contains("basewib")) {
            return true;
        }
        return DEFAULT_BASEWIB_IDS.contains(groupId)
                || DEFAULT_BASEWIB_IDS.contains(AutoSendModels.normalizeDialogId(groupId));
    }

    private static String formatRp(double amount) {
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.US);
        return "Rp " + nf.format(Math.round(amount)).replace(",", ".");
    }

    private static Integer parseMoneyValue(String numStr, String unit) {
        if (numStr == null) return null;
        String raw = numStr.trim();
        if (raw.isEmpty()) return null;
        String u = unit == null ? "" : unit.toLowerCase(Locale.ROOT);
        if ("jt".equals(u) || "juta".equals(u)) {
            return (int) Math.round(Double.parseDouble(raw.replace(",", ".")) * 1_000_000.0);
        }
        if ("k".equals(u) || "rb".equals(u) || "ribu".equals(u)) {
            return (int) Math.round(Double.parseDouble(raw.replace(",", ".")) * 1_000.0);
        }
        if (raw.matches("\\d{1,3}(?:[.,]\\d{3})+")) {
            return Integer.parseInt(raw.replaceAll("[.,]", ""));
        }
        if (raw.matches("\\d+")) {
            int n = Integer.parseInt(raw);
            if (n >= 500) return n;
        }
        return null;
    }

    private static String stripNoise(String text) {
        String s = URL_RE.matcher(text == null ? "" : text).replaceAll(" ");
        s = MENTION_RE.matcher(s).replaceAll(" ");
        s = TIME_AND_247_RE.matcher(s).replaceAll(" ");
        s = RESOLUTION_RE.matcher(s).replaceAll(" ");
        s = PLAN_USER_RE.matcher(s).replaceAll(" ");
        return s;
    }

    private static List<MoneyMention> extractMoneyMentions(String segment, boolean includePerak) {
        StringBuilder scrubbedBuf = new StringBuilder(segment);
        Matcher npm = NON_PRICE_SPEC_RE.matcher(segment);
        while (npm.find()) {
            for (int i = npm.start(); i < npm.end(); i++) scrubbedBuf.setCharAt(i, ' ');
        }
        String scrubbed = scrubbedBuf.toString();

        List<MoneyMention> results = new ArrayList<>();
        Matcher m = MONEY_RE.matcher(scrubbed);
        while (m.find()) {
            String unit = m.group("unit");
            Integer amount = parseMoneyValue(m.group("num"), unit);
            if (amount == null) continue;
            boolean isPlus = m.group("plus") != null;
            String rawTxt = m.group(0).trim().toLowerCase(Locale.ROOT);
            if (unit == null && !rawTxt.contains("rp") && amount >= 2020 && amount <= 2035) continue;
            results.add(new MoneyMention(amount, isPlus, m.start(), m.end()));
        }

        if (includePerak) {
            Matcher pm = PERAK_RE.matcher(scrubbed);
            while (pm.find()) {
                int ps = pm.start();
                int pe = pm.end();
                boolean overlaps = false;
                for (MoneyMention mm : results) {
                    if (!(pe <= mm.start || ps >= mm.end)) {
                        overlaps = true;
                        break;
                    }
                }
                if (overlaps) continue;
                String raw = pm.group(1);
                int amount = raw.matches("\\d{1,3}(?:[.,]\\d{3})+")
                        ? Integer.parseInt(raw.replaceAll("[.,]", ""))
                        : (int) Math.round(Double.parseDouble(raw.replace(",", ".")));
                if (amount < 100 || amount > 500_000) continue;
                String prefixSlice = scrubbed.substring(Math.max(0, ps - 3), ps);
                boolean plus = Pattern.compile("\\+\\s*$").matcher(prefixSlice).find();
                results.add(new MoneyMention(amount, plus, ps, pe));
            }
        }
        results.sort((a, b) -> Integer.compare(a.start, b.start));
        return results;
    }

    private static String detectCategory(String text) {
        String low = text.toLowerCase(Locale.ROOT);
        if (Pattern.compile("\\b(?:hias\\s+wording|hias\\s+wd|hias\\s+ch)\\b").matcher(low).find()) return "hias_wording";
        if (Pattern.compile("\\brapch\\b").matcher(low).find()) return "rapch_slot";
        if (Pattern.compile("\\b(?:nokos|no\\s+kos|nomor\\s+kosong)\\b").matcher(low).find()) return "nokos";
        if (Pattern.compile("\\b(?:tg\\s*prem|tprem|tele\\s*prem|teleprem|telegram\\s*prem(?:ium)?|prem(?:ium)?\\s*(?:tele|tg))\\b").matcher(low).find()) return "telegram_premium";
        if (Pattern.compile("\\b(?:telestars?|tele\\s*stars?|tg\\s*stars?|tgstars?|telegram\\s*stars?)\\b").matcher(low).find()) return "telegram_stars";
        if (Pattern.compile("\\bstars?\\b").matcher(low).find() && !Pattern.compile("\\b(?:brawl\\s+stars?|honkai\\s+star|star\\s+rail|starlight)\\b").matcher(low).find()) return "telegram_stars";
        if (Pattern.compile("\\b(?:fee\\s*convert|fee\\s*cv|convert\\s*ewallet|cv\\s*ewallet|cv\\s*(?:dana|ovo|gopay|spay|shopeepay)|ewallet\\s*(?:prem|non\\s*prem))\\b").matcher(low).find()) return "fee_convert";
        if (Pattern.compile("\\b(?:convert|cv)\\b").matcher(low).find() && !Pattern.compile("\\bstars?\\b").matcher(low).find()) return "fee_convert";
        if (Pattern.compile("\\b(?:ch\\s*custom|channel\\s*custom|ch\\s*ready|channel\\s*ready|ch\\s*payment|channel\\s*payment|ch\\s*literasi|channel\\s*literasi|ch\\s*pay|1x\\s*sell)\\b").matcher(low).find()) return "channel_custom";
        if (Pattern.compile("\\b(?:bio\\s*(?:ig|instagram|twitter|x)|bundle\\s*(?:ig|instagram|bot|wa\\b|wa\\s*business)|wa\\s*business)\\b").matcher(low).find()) return "social_bio_bundle";
        if (Pattern.compile("\\b(?:profile\\s*package|short\\s*bio|bio\\s*non[\\s-]*prem(?:ium)?|bio\\s*prem(?:ium)?|fake\\s*loc(?:ation)?|fakeloc|start\\s*page|startpage|name\\s*finder|namefinder|bundle\\s*(?:prem|non[\\s-]*prem))\\b").matcher(low).find()) return "profile_package";
        if (Pattern.compile("\\b(?:wording|wd\\s*custom|wd\\s*ba|\\bhfw\\b|half\\s*thesa(?:urus)?|full\\s*thesa(?:urus)?|fee\\s*thesa(?:urus)?|thesaurus|fee\\s*diksi|\\bdiksi\\b)\\b").matcher(low).find()) return "wording_custom";
        return null;
    }

    private static List<PriceViolation> checkTelegramPremium(String clause) {
        List<PriceViolation> violations = new ArrayList<>();
        String[] subParts = clause.split("\\s+&\\s+|\\s+dan\\s+|,\\s*");
        Integer lastBasePrice = null;
        for (String sp : subParts) {
            String low = sp.trim().toLowerCase(Locale.ROOT);
            if (low.isEmpty()) continue;
            List<MoneyMention> mentions = extractMoneyMentions(sp, true);
            for (int i = 0; i < mentions.size(); i++) {
                MoneyMention mm = mentions.get(i);
                int prevEnd = i > 0 ? mentions.get(i - 1).end : 0;
                int nextStart = i + 1 < mentions.size() ? mentions.get(i + 1).start : low.length();
                String leftCtx = low.substring(Math.max(prevEnd, Math.max(0, mm.start - 22)), mm.start);
                String rightCtx = low.substring(mm.end, Math.min(low.length(), Math.min(mm.end + 22, nextStart)));
                String addonCtx = low.substring(Math.max(prevEnd, Math.max(0, mm.start - 10)), Math.min(low.length(), Math.min(mm.end + 22, nextStart)));

                if (mm.isPlus && lastBasePrice != null && Pattern.compile("\\b(?:luar|nokluar|no\\s*luar)\\b").matcher(addonCtx).find()) {
                    int combined = lastBasePrice + mm.amount;
                    if (combined < 60_000) {
                        violations.add(new PriceViolation("Telegram Premium", "Teleprem Login 1b Nokluar", formatRp(combined), formatRp(60_000)));
                    }
                    continue;
                }
                if (mm.isPlus) continue;

                String ctx = leftCtx + " " + rightCtx;
                int minReq;
                String label;
                if (Pattern.compile("(?:1y|1\\s*thn?|1\\s*tahun|12\\s*b(?:ln|ulan)?|12m)\\b").matcher(ctx).find()) {
                    minReq = 485_000; label = "Teleprem Gift 1 Tahun";
                } else if (Pattern.compile("(?:6\\s*b(?:ln|ulan)?|6m)\\b").matcher(ctx).find()) {
                    minReq = 275_000; label = "Teleprem Gift 6 Bulan";
                } else if (Pattern.compile("(?:3\\s*b(?:ln|ulan)?|3m)\\b").matcher(ctx).find()) {
                    minReq = 205_000; label = "Teleprem Gift 3 Bulan";
                } else if (Pattern.compile("\\b(?:nokluar|no\\s*luar|nomor\\s*luar|luar)\\b").matcher(ctx).find()) {
                    minReq = 60_000; label = "Teleprem Login 1b Nokluar";
                } else {
                    minReq = 58_000; label = "Teleprem Login 1b Indo";
                    lastBasePrice = mm.amount;
                }
                if (mm.amount < minReq) {
                    violations.add(new PriceViolation("Telegram Premium", label, formatRp(mm.amount), formatRp(minReq)));
                }
            }
        }
        return violations;
    }

    private static List<PriceViolation> checkTelegramStars(String clause, String starsRateTier) {
        List<PriceViolation> violations = new ArrayList<>();
        String low = clause.toLowerCase(Locale.ROOT);
        boolean isConvert = Pattern.compile("\\b(?:convert|cv|convet|cairin|tampung)\\b").matcher(low).find();
        int minP;
        String label;
        if (isConvert) {
            if (Pattern.compile("\\b(?:gift|paid\\s*mess(?:age)?|pm)\\b").matcher(low).find()) {
                minP = 180; label = "Convert Stars Gift/Paid Mess";
            } else {
                minP = 170; label = "Convert Stars Via Reaction";
            }
        } else if ("store".equalsIgnoreCase(starsRateTier)) {
            minP = 340; label = "Telegram Stars Topup/Gift (Store)";
        } else {
            minP = 320; label = "Telegram Stars Topup/Gift (Firsthand)";
        }

        Matcher pm = PERAK_RE.matcher(clause);
        while (pm.find()) {
            double val = Double.parseDouble(pm.group(1).replace(",", "."));
            if (val >= 50 && val <= 2000 && val < minP) {
                violations.add(new PriceViolation("Telegram Stars", label, Math.round(val) + "P/star", minP + "P/star"));
            }
        }
        Pattern[] pairPatterns = {STARS_LEFT_RE, STARS_RIGHT_RE};
        for (Pattern pat : pairPatterns) {
            Matcher m = pat.matcher(clause);
            while (m.find()) {
                int qty = Integer.parseInt(m.group("qty"));
                Integer priceIdr = parseMoneyValue(m.group("num"), m.group("unit"));
                if (qty <= 0 || priceIdr == null) continue;
                double perStar = (double) priceIdr / qty;
                if (perStar + 1e-6 < minP) {
                    violations.add(new PriceViolation("Telegram Stars", label, Math.round(perStar) + "P/star", minP + "P/star"));
                }
            }
        }
        return violations;
    }

    private static List<PriceViolation> checkNokos(String clause) {
        List<PriceViolation> violations = new ArrayList<>();
        String low = clause.toLowerCase(Locale.ROOT);
        for (MoneyMention mm : extractMoneyMentions(clause, true)) {
            if (mm.isPlus) continue;
            String left = low.substring(Math.max(0, mm.start - 26), mm.start);
            String window = low.substring(Math.max(0, mm.start - 26), Math.min(low.length(), mm.end + 16));
            String ctx = left.trim().isEmpty() ? window : left.trim();

            int minReq;
            String label;
            if (Pattern.compile("\\b(?:usa|luar|nokluar|no\\s*luar)\\b").matcher(ctx).find()
                    || Pattern.compile("\\b(?:usa|luar)\\b").matcher(window).find()) {
                minReq = 12_000; label = "Nokos USA / Luar";
            } else if (Pattern.compile("\\b(?:tele|telegram|tg)\\s*fs\\b|\\bfs\\b").matcher(window).find()) {
                minReq = 5_500; label = "Nokos Tele FS";
            } else if (Pattern.compile("\\b(?:tele|telegram|tg)(?:\\s*nfs)?\\b|\\bnfs\\b").matcher(window).find()) {
                minReq = 4_000; label = "Nokos Tele NFS";
            } else if (Pattern.compile("\\b(?:wa|whatsapp)\\b").matcher(window).find()) {
                minReq = 3_500; label = "Nokos WA";
            } else {
                minReq = 2_500; label = "Nokos All Apk";
            }
            if (mm.amount < minReq) {
                violations.add(new PriceViolation("Nokos", label, formatRp(mm.amount), formatRp(minReq)));
            }
        }
        return violations;
    }

    private static List<PriceViolation> checkGenericMinimum(String category, String clause) {
        List<PriceViolation> violations = new ArrayList<>();
        String low = clause.toLowerCase(Locale.ROOT);
        for (MoneyMention mm : extractMoneyMentions(clause, true)) {
            if (mm.isPlus) continue;
            String window = low.substring(Math.max(0, mm.start - 32), Math.min(low.length(), mm.end + 18));
            int minReq = 0;
            String label = category;
            if ("hias_wording".equals(category)) {
                if (Pattern.compile("\\bvery\\s*hard\\b|\\bvh\\b").matcher(window).find()) { minReq = 6_000; label = "Hias Wording (Very Hard)"; }
                else if (Pattern.compile("\\bhard\\b").matcher(window).find()) { minReq = 4_000; label = "Hias Wording (Hard)"; }
                else { minReq = 2_000; label = "Hias Wording (Easy)"; }
            } else if ("rapch_slot".equals(category)) {
                if (Pattern.compile("\\b(?:per\\s*slot|/slot|ready\\s*slot)\\b|\\d+\\s*slot\\b").matcher(window).find()) {
                    minReq = 1_000; label = "Harga Rapch per Slot";
                }
            } else if ("profile_package".equals(category)) {
                if (Pattern.compile("bundle\\s*non[\\s-]*prem").matcher(window).find()) {
                    minReq = window.contains("9s") ? 7_700 : 6_800; label = "Profile Bundle Non Premium";
                } else if (Pattern.compile("bundle\\s*prem").matcher(window).find()) { minReq = 12_000; label = "Profile Bundle Premium"; }
                else if (Pattern.compile("bio\\s*prem").matcher(window).find()) { minReq = 5_000; label = "Bio Premium"; }
                else if (Pattern.compile("bio\\s*non[\\s-]*prem").matcher(window).find()) { minReq = 3_000; label = "Bio Non Premium"; }
                else if (Pattern.compile("start\\s*page|startpage").matcher(window).find()) { minReq = 4_000; label = "Start Page"; }
                else if (Pattern.compile("fake\\s*loc|fakeloc").matcher(window).find()) { minReq = 3_000; label = "Fake Location"; }
                else { minReq = 2_000; label = "Profile Package"; }
            } else if ("social_bio_bundle".equals(category)) {
                if (Pattern.compile("bundle\\s*wa|wa\\s*business").matcher(window).find()) { minReq = 12_000; label = "Bundle WA Business"; }
                else if (Pattern.compile("bundle\\s*bot").matcher(window).find()) { minReq = 10_000; label = "Bundle Bot"; }
                else if (Pattern.compile("bundle\\s*(?:ig|instagram)").matcher(window).find()) { minReq = 8_000; label = "Bundle Instagram"; }
                else if (Pattern.compile("moodboard|\\bmb\\b").matcher(window).find()) { minReq = 2_000; label = "Moodboard Sosmed"; }
                else { minReq = 5_000; label = "Bio Instagram / Twitter"; }
            } else if ("channel_custom".equals(category)) {
                if (Pattern.compile("moodboard|\\bmb\\b|slide").matcher(window).find()) {
                    minReq = 1_000; label = "Moodboard Channel";
                } else {
                    boolean payLit = Pattern.compile("\\b(?:payment|pay|literasi|lit)\\b").matcher(low).find();
                    if (window.contains("long")) minReq = payLit ? 42_000 : 40_000;
                    else if (window.contains("medium") || window.contains("med")) minReq = payLit ? 36_000 : 30_000;
                    else minReq = payLit ? 22_000 : 15_000;
                    label = payLit ? "Channel Payment/Literasi" : "Channel Custom/Ready";
                }
            } else if ("wording_custom".equals(category)) {
                boolean isBa = Pattern.compile("\\bba\\b|6\\s*items?").matcher(low).find();
                boolean isHfw = Pattern.compile("\\bhfw\\b").matcher(low).find();
                if (isBa) { minReq = 25_000; label = "Wording Custom BA"; }
                else if (isHfw) { minReq = 20_000; label = "Package Wording HFW"; }
                else { minReq = 3_000; label = "Wording Custom"; }
            } else if ("fee_convert".equals(category)) {
                boolean isNonPrem = Pattern.compile("\\bnon[\\s-]*prem(?:ium)?\\b").matcher(low).find();
                minReq = isNonPrem ? 2_000 : 1_000;
                label = isNonPrem ? "Fee Convert Ewallet Non Prem" : "Fee Convert Ewallet";
            }
            if (minReq > 0 && mm.amount < minReq) {
                violations.add(new PriceViolation(category, label, formatRp(mm.amount), formatRp(minReq)));
            }
        }
        return violations;
    }

    public static ValidationResult validateReply(
            String replyText,
            String productName,
            String productCategory,
            String starsRateTier
    ) {
        String fullText = stripNoise(replyText);
        String productCtx = stripNoise((productName == null ? "" : productName) + " " + (productCategory == null ? "" : productCategory));
        String defaultCat = detectCategory(productCtx);
        if (NON_BASEWIB_SHIELD_RE.matcher(productCtx).find() && defaultCat == null) {
            defaultCat = null;
        }

        String[] lines = fullText.split("\\R");
        List<String> clauses = new ArrayList<>();
        for (String ln : lines) {
            String trimmed = ln.trim();
            if (trimmed.isEmpty()) continue;
            String[] parts = trimmed.split("[•|;]|\\.(?:\\s+|$)|(?<!\\d),(?!\\d{1,3}(?:[kK]|000|\\b))|,\\s+");
            for (String p : parts) {
                if (!p.trim().isEmpty()) clauses.add(p.trim());
            }
        }

        List<PriceViolation> violations = new ArrayList<>();
        String activeCat = null;
        for (String clause : clauses) {
            Matcher shield = NON_BASEWIB_SHIELD_RE.matcher(clause);
            String explicitCat = detectCategory(clause);
            String evalClause = clause;
            if (shield.find()) {
                String before = clause.substring(0, shield.start()).trim();
                String catBefore = detectCategory(before);
                if (catBefore != null) {
                    explicitCat = catBefore;
                    evalClause = before;
                } else {
                    activeCat = null;
                    continue;
                }
            }
            if (explicitCat != null) activeCat = explicitCat;
            String targetCat = explicitCat != null ? explicitCat : (activeCat != null ? activeCat : defaultCat);
            if (targetCat == null) continue;

            if ("telegram_premium".equals(targetCat)) {
                violations.addAll(checkTelegramPremium(evalClause));
            } else if ("telegram_stars".equals(targetCat)) {
                violations.addAll(checkTelegramStars(evalClause, starsRateTier));
            } else if ("nokos".equals(targetCat)) {
                violations.addAll(checkNokos(evalClause));
            } else {
                violations.addAll(checkGenericMinimum(targetCat, evalClause));
            }
        }
        return new ValidationResult(violations.isEmpty(), violations);
    }
}
