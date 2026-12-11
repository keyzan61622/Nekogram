package app.nyxgram.autosend;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AutoSendEngineTest {

    @Test
    public void testNormalizeObfuscatedText() {
        String styled = "\uD835\uDC16\uD835\uDC13\uD835\uDC01 \u200BCanva Pro \u201cmurah\u201d";
        String norm = TextNormalizer.normalizeObfuscatedText(styled, false);
        assertEquals("WTB Canva Pro \"murah\"", norm);
    }

    @Test
    public void testIgnoreFilterBlocksBotAndJgnReplyAndAdminTrap() {
        assertTrue(IgnoreFilter.shouldIgnoreMessage(true, "MyBot", "mybot", "BASE WTB", null, null, "wtb canva").ignored);
        assertTrue(IgnoreFilter.shouldIgnoreMessage(false, "User", "user", "BASE WTB", "JGN REPLY", null, "wtb canva").ignored);
        assertTrue(IgnoreFilter.shouldIgnoreMessage(false, "‼️JGN REPLY‼️", "x", "BASE WTB", null, null, "wtb canva").ignored);
        assertTrue(IgnoreFilter.shouldIgnoreMessage(false, "Admin", "admin", "BASE WTB", null, null, "admin mau tes pengguna bot").ignored);
        assertTrue(IgnoreFilter.shouldIgnoreMessage(false, "Buyer", "buyer", "BASE WTB", null, null, "🛍️ test").ignored);
        assertFalse(IgnoreFilter.shouldIgnoreMessage(false, "Buyer", "buyer", "BASE WTB", "WTB", null, "🛍️ wtb canva pro 1 bulan").ignored);
    }

    @Test
    public void testPaidPromoteDetectorDistinguishesBuyerVsAd() {
        PaidPromoteDetector detector = new PaidPromoteDetector();
        PaidPromoteDetector.DetectionResult buyer = detector.classifyMessage(
                "🛍️ wtb canva pro 1 bulan yang legal ya, budget 10k ada yg ready?",
                "BASE WTB",
                "WTB",
                80,
                true
        );
        assertFalse(buyer.paidPromote);

        PaidPromoteDetector.DetectionResult promo = detector.classifyMessage(
                "OPEN ORDER CANVA PRO & NETFLIX!\n• Canva 5k\n• Netflix 25k\n• Spotify 15k\nMinat DM @tokopremium cek katalog t.me/tokopremium",
                "BASE WTB",
                null,
                80,
                true
        );
        assertTrue(promo.paidPromote);
    }

    @Test
    public void testKeywordMatcherPositiveNegativeWtsAndSerbaSerbi() {
        KeywordMatcher matcher = new KeywordMatcher();
        AutoSendModels.AutoSendRule canvaRule = new AutoSendModels.AutoSendRule(
                "Canva Pro",
                true,
                Arrays.asList("canva", "canva pro"),
                Arrays.asList("cari partner", "jasa edit"),
                "Ready {product_name} kak {sender} ({price})!",
                10000,
                "App Prem",
                false
        );
        AutoSendModels.AutoSendRule serbaRule = new AutoSendModels.AutoSendRule(
                "Semua Produk",
                true,
                Collections.emptyList(),
                Collections.emptyList(),
                "Halo kak {sender}, produk ready!",
                0,
                "",
                true
        );

        List<AutoSendModels.AutoSendRule> rules = Arrays.asList(serbaRule, canvaRule);

        AutoSendModels.MatchResult hit = matcher.matchMessage(
                "wtb canva pro 1 bulan adakah?",
                rules,
                "Rina",
                "BASE WTB",
                null,
                true
        );
        assertTrue(hit.matched);
        assertEquals("Canva Pro", hit.rule.name);
        assertEquals("Ready Canva Pro kak Rina (Rp 10.000)!", hit.suggestedReply);

        AutoSendModels.MatchResult neg = matcher.matchMessage(
                "wtb canva tapi lagi cari partner nih",
                Collections.singletonList(canvaRule),
                "Rina",
                "BASE WTB",
                null,
                true
        );
        assertFalse(neg.matched);

        AutoSendModels.MatchResult wts = matcher.matchMessage(
                "WTS canva pro murah open order minat DM",
                rules,
                "Seller",
                "BASE WTB",
                null,
                true
        );
        assertFalse(wts.matched);

        AutoSendModels.MatchResult oot = matcher.matchMessage(
                "butuh temen mabar nih ada yg mau?",
                Collections.singletonList(serbaRule),
                "User",
                "BASE WTB",
                null,
                true
        );
        assertFalse(oot.matched);
    }

    @Test
    public void testBaseWibPriceGuard() {
        assertTrue(BaseWibPriceGuard.isBasewibGroup(-1001611324665L, "BASE WIB", "basewib"));
        assertFalse(BaseWibPriceGuard.isBasewibGroup(-100999999L, "BASE WTB", "basewtb"));

        BaseWibPriceGuard.ValidationResult badTeleprem = BaseWibPriceGuard.validateReply(
                "Ready Teleprem login 54k ya kak",
                "Teleprem",
                "Telegram Premium",
                "firsthand"
        );
        assertFalse(badTeleprem.valid);

        BaseWibPriceGuard.ValidationResult goodTeleprem = BaseWibPriceGuard.validateReply(
                "Ready Teleprem login 58k ya kak",
                "Teleprem",
                "Telegram Premium",
                "firsthand"
        );
        assertTrue(goodTeleprem.valid);

        BaseWibPriceGuard.ValidationResult freeCanva = BaseWibPriceGuard.validateReply(
                "Ready Canva Pro cuma 5k!",
                "Canva Pro",
                "App Prem",
                "firsthand"
        );
        assertTrue(freeCanva.valid);
    }

    @Test
    public void testWtbsAliasesAndKeywordsWithPunctuation() {
        assertEquals(Arrays.asList("twitter", "twt", "X", "Disney+"),
                AutoSendModels.parsePositiveKeywords("twitter / twt / X, Disney+"));
        assertEquals(Collections.singletonList("Jan/Feb"), AutoSendModels.parsePositiveKeywords("Jan/Feb"));
        assertEquals("disney+", KeywordMatcher.findMatchingKeyword("wtb disney+ yang sharing", Collections.singletonList("Disney+")));
        assertEquals("disney+", KeywordMatcher.findMatchingKeyword("wtb disney+?", Collections.singletonList("Disney+")));
        assertNull(KeywordMatcher.findMatchingKeyword("wtb disney yang sharing", Collections.singletonList("Disney+")));
        assertNull(KeywordMatcher.findMatchingKeyword("igsuper", Collections.singletonList("ig")));
    }

    @Test
    public void testWtbsIgnoresReportedAndClosedRequests() {
        KeywordMatcher matcher = new KeywordMatcher();
        AutoSendModels.AutoSendRule rule = new AutoSendModels.AutoSendRule(
                "Canva", true, Collections.singletonList("canva"), Collections.emptyList(),
                "Ready {product_name}", 1000, "", false);
        List<AutoSendModels.AutoSendRule> rules = Collections.singletonList(rule);

        assertFalse(matcher.matchMessage("Dia bilang \"wtb canva\", ini cuma cerita", rules, "", "", null, true).matched);
        assertFalse(matcher.matchMessage("Buyer: wtb canva\nSeller: sudah punya stok", rules, "", "", null, true).matched);
        assertFalse(matcher.matchMessage("#wtb canva, udah dapat ya!", rules, "", "", null, true).matched);
        assertFalse(matcher.matchMessage("Buyer: wtb canva\nSekarang aku cari netflix", rules, "", "", null, true).matched);
        assertTrue(matcher.matchMessage("Seller: sebelumnya nawarin Netflix\nSekarang aku cari canva", rules, "", "", null, true).matched);
        assertTrue(matcher.matchMessage("#wtb \"Canva\" 1 bulan, ada yang ready?", rules, "", "", null, true).matched);
    }

    @Test
    public void testNormalizeDialogIdAndChannelSenderFallback() {
        assertEquals(-5900651458L, AutoSendModels.normalizeDialogId(-1005900651458L));
        assertEquals(-5900651458L, AutoSendModels.normalizeDialogId(1005900651458L));
        assertEquals(-5900651458L, AutoSendModels.normalizeDialogId(-5900651458L));
        assertEquals(-5900651458L, AutoSendModels.normalizeDialogId(5900651458L));
        assertTrue(BaseWibPriceGuard.isBasewibGroup(-1611324665L, "Some Group", ""));

        KeywordMatcher matcher = new KeywordMatcher();
        AutoSendModels.AutoSendRule rule = new AutoSendModels.AutoSendRule(
                "Canva Pro",
                true,
                Collections.singletonList("canva"),
                Collections.emptyList(),
                "Ready {product_name} kak {sender}, silakan DM ya!",
                10000,
                "",
                false
        );
        AutoSendModels.MatchResult channelPost = matcher.matchMessage(
                "#wtb canva pro 1b fast",
                Collections.singletonList(rule),
                "",
                "VELORA ARCHIVE · CHAT",
                null,
                true
        );
        assertTrue(channelPost.matched);
        assertEquals("Ready Canva Pro kak, silakan DM ya!", channelPost.suggestedReply);
    }
}
