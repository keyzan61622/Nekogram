package app.nyxgram.autosend;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.LaunchActivity;

import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-account coordinator bridging incoming Telegram messages to the WTBS Keyword Auto-Send pipeline.
 */
public final class NyxAutoSendManager implements NotificationCenter.NotificationCenterDelegate {

    private static final String MATCH_CHANNEL_ID = "nyx_autosend_match";
    private static final NyxAutoSendManager[] INSTANCES = new NyxAutoSendManager[UserConfig.MAX_ACCOUNT_COUNT];
    private static final SecureRandom RNG = new SecureRandom();
    private static volatile boolean observersInitialized;

    private final int currentAccount;
    private final DispatchQueue workerQueue = new DispatchQueue("nyxAutoSendQueue");
    private final PaidPromoteDetector paidPromoteDetector = new PaidPromoteDetector();
    private final KeywordMatcher keywordMatcher = new KeywordMatcher();
    private final Map<Long, Long> perChatLastSentMs = new HashMap<>();
    private final Deque<Long> recentMinuteSends = new ArrayDeque<>();

    public static NyxAutoSendManager getInstance(int account) {
        if (account < 0 || account >= INSTANCES.length) {
            account = 0;
        }
        NyxAutoSendManager inst = INSTANCES[account];
        if (inst == null) {
            synchronized (NyxAutoSendManager.class) {
                inst = INSTANCES[account];
                if (inst == null) {
                    inst = new NyxAutoSendManager(account);
                    INSTANCES[account] = inst;
                }
            }
        }
        return inst;
    }

    private NyxAutoSendManager(int currentAccount) {
        this.currentAccount = currentAccount;
    }

    public static void initAllAccounts() {
        if (observersInitialized) return;
        observersInitialized = true;
        AndroidUtilities.runOnUIThread(() -> {
            for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
                NyxAutoSendManager mgr = getInstance(i);
                NotificationCenter.getInstance(i).addObserver(mgr, NotificationCenter.didReceiveNewMessages);
            }
        });
    }

    @Override
    @SuppressWarnings("unchecked")
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id != NotificationCenter.didReceiveNewMessages || args == null || args.length < 4) {
            return;
        }
        long dialogId = args[0] instanceof Long ? (Long) args[0] : 0L;
        if (dialogId >= 0) {
            return;
        }
        boolean scheduled = args[2] instanceof Boolean && (Boolean) args[2];
        int mode = args[3] instanceof Integer ? (Integer) args[3] : 0;
        if (scheduled || mode != 0 || !(args[1] instanceof java.util.List<?>)) {
            return;
        }
        java.util.List<MessageObject> list = (java.util.List<MessageObject>) args[1];
        MessagesController mc = MessagesController.getInstance(currentAccount);
        TLRPC.Chat chat = mc.getChat(-dialogId);
        int nowSec = ConnectionsManager.getInstance(currentAccount).getCurrentTime();
        for (MessageObject obj : list) {
            if (obj == null || obj.messageOwner == null || obj.isOut()) continue;
            if (nowSec > 0 && obj.messageOwner.date > 0 && (nowSec - obj.messageOwner.date) > 120) {
                continue;
            }
            long senderUid = obj.messageOwner.from_id instanceof TLRPC.TL_peerUser ? obj.messageOwner.from_id.user_id : 0;
            TLRPC.User sender = senderUid > 0 ? mc.getUser(senderUid) : null;
            onIncomingMessage(obj, chat, sender, false);
        }
    }

    public void onIncomingMessage(MessageObject obj, TLRPC.Chat chat, TLRPC.User sender, boolean fromGetDifference) {
        if (obj == null || obj.messageOwner == null || obj.isOut()) {
            return;
        }
        if (obj.messageOwner.action != null) {
            return;
        }
        CharSequence rawSeq = obj.messageOwner.message;
        if (TextUtils.isEmpty(rawSeq)) {
            return;
        }
        String rawText = rawSeq.toString().trim();
        if (rawText.isEmpty()) {
            return;
        }

        long dialogId = obj.getDialogId();
        if (dialogId >= 0) {
            return; // Only groups, supergroups, and channels
        }

        if (fromGetDifference) {
            int nowSec = ConnectionsManager.getInstance(currentAccount).getCurrentTime();
            if (nowSec - obj.messageOwner.date > 90) {
                return;
            }
        }

        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        AutoSendModels.AutoSendConfig config = store.getConfigSnapshot();
        if (!config.enabled || !store.isGroupWhitelisted(dialogId)) {
            return;
        }

        if (config.channelPostsOnly) {
            boolean isChannel = chat != null && ChatObject.isChannel(chat) && !chat.megagroup;
            boolean fromChannelPeer = obj.messageOwner.from_id instanceof TLRPC.TL_peerChannel;
            boolean fwdFromChannel = obj.messageOwner.fwd_from != null && (
                    obj.messageOwner.fwd_from.channel_post != 0
                            || obj.messageOwner.fwd_from.from_id instanceof TLRPC.TL_peerChannel
                            || obj.messageOwner.fwd_from.saved_from_peer instanceof TLRPC.TL_peerChannel
            );
            if (!isChannel && !fromChannelPeer && !fwdFromChannel) {
                return;
            }
        }

        final int msgId = obj.getId();
        if (!store.markMessageProcessedIfNew(dialogId, msgId)) {
            return;
        }

        final String chatTitle = chat != null && !TextUtils.isEmpty(chat.title) ? chat.title : ("Chat " + dialogId);
        final String chatUsername = chat != null ? ChatObject.getPublicUsername(chat) : null;
        final String postAuthor = extractAuthorSignature(obj.messageOwner);
        final String fwdFromName = obj.messageOwner.fwd_from != null ? obj.messageOwner.fwd_from.from_name : null;

        final boolean senderIsBot = sender != null && sender.bot;
        final String senderUsername = sender != null ? sender.username : null;
        final String senderName = buildSenderDisplayName(sender);
        final String logSenderName = senderName.isEmpty() ? "Menfess/Channel" : senderName;

        workerQueue.postRunnable(() -> evaluateAndDispatch(
                obj, dialogId, msgId, chatTitle, chatUsername, postAuthor, fwdFromName,
                senderIsBot, senderName, logSenderName, senderUsername, rawText, config, store
        ));
    }

    private void evaluateAndDispatch(
            MessageObject obj,
            long dialogId,
            int msgId,
            String chatTitle,
            String chatUsername,
            String postAuthor,
            String fwdFromName,
            boolean senderIsBot,
            String senderName,
            String logSenderName,
            String senderUsername,
            String rawText,
            AutoSendModels.AutoSendConfig config,
            AutoSendStore store
    ) {
        try {
            IgnoreFilter.IgnoreResult ignoreRes = IgnoreFilter.shouldIgnoreMessage(
                    senderIsBot, senderName, senderUsername, chatTitle, postAuthor, fwdFromName, rawText
            );
            if (ignoreRes.ignored) {
                store.addLog("SKIP_IGNORE", dialogId, chatTitle, msgId, logSenderName, "", ignoreRes.reason);
                return;
            }

            if (config.paidPromoteDetection) {
                PaidPromoteDetector.DetectionResult promo = paidPromoteDetector.classifyMessage(
                        rawText, chatTitle, postAuthor, config.charLimit, config.charLimitEnabled
                );
                if (promo.paidPromote) {
                    store.addLog("SKIP_PROMO", dialogId, chatTitle, msgId, logSenderName, "", promo.reason);
                    return;
                }
            }

            List<AutoSendModels.AutoSendRule> rules = store.getRulesSnapshot();
            AutoSendModels.MatchResult match = keywordMatcher.matchMessage(
                    rawText, rules, senderName, chatTitle, postAuthor, config.strictWtbFilter
            );
            if (!match.matched || match.rule == null) {
                return;
            }

            String replyText = config.subtleTextVariation
                    ? applySubtleVariation(match.suggestedReply)
                    : match.suggestedReply;

            if (config.basewibPriceGuardEnabled && BaseWibPriceGuard.isBasewibGroup(dialogId, chatTitle, chatUsername)) {
                BaseWibPriceGuard.ValidationResult bw = BaseWibPriceGuard.validateReply(
                        replyText, match.rule.name, match.rule.productCategory, config.starsRateTier
                );
                if (!bw.valid) {
                    store.addLog("BLOCK_BASEWIB", dialogId, chatTitle, msgId, logSenderName, match.rule.name, bw.shortReason());
                    return;
                }
            }

            if (config.dryRunConfirmMode) {
                store.addLog("MATCH_DRY_RUN", dialogId, chatTitle, msgId, logSenderName, match.rule.name, "Draft: " + replyText);
                postMatchNotification(chatTitle, logSenderName, match.rule.name, replyText, dialogId, msgId);
                return;
            }

            long delayMs = computeDispatchDelayMs(dialogId, config);
            if (delayMs < 0) {
                store.addLog("SKIP_RATELIMIT", dialogId, chatTitle, msgId, logSenderName, match.rule.name, "Rate limit / cooldown per chat aktif");
                return;
            }

            final String finalReply = replyText;
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    AutoSendModels.AutoSendConfig latestCfg = store.getConfigSnapshot();
                    if (!latestCfg.enabled || latestCfg.dryRunConfirmMode) {
                        return;
                    }
                    MessageObject replyToTop = findReplyToTop(obj);
                    SendMessagesHelper.SendMessageParams params = SendMessagesHelper.SendMessageParams.of(
                            finalReply,
                            dialogId,
                            obj,
                            replyToTop,
                            null,
                            false,
                            null,
                            null,
                            null,
                            true,
                            0,
                            0,
                            null,
                            false
                    );
                    SendMessagesHelper.getInstance(currentAccount).sendMessage(params);
                    store.addLog("AUTO_REPLY_OK", dialogId, chatTitle, msgId, logSenderName, match.rule.name, finalReply);
                } catch (Throwable sendErr) {
                    FileLog.e(sendErr);
                    store.addLog("AUTO_REPLY_ERR", dialogId, chatTitle, msgId, logSenderName, match.rule.name, String.valueOf(sendErr.getMessage()));
                }
            }, delayMs);
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    private synchronized long computeDispatchDelayMs(long dialogId, AutoSendModels.AutoSendConfig config) {
        long now = System.currentTimeMillis();
        while (!recentMinuteSends.isEmpty() && now - recentMinuteSends.peekFirst() > 60_000L) {
            recentMinuteSends.pollFirst();
        }
        int maxPerMin = Math.max(1, config.maxRepliesPerMinute);
        if (recentMinuteSends.size() >= maxPerMin) {
            return -1L;
        }
        Long lastChatMs = perChatLastSentMs.get(dialogId);
        long cooldownMs = Math.max(1, config.perChatCooldownSec) * 1000L;
        if (lastChatMs != null && (now - lastChatMs) < cooldownMs) {
            return -1L;
        }

        int minD = Math.max(300, config.minDelayMs);
        int maxD = Math.max(minD, config.maxDelayMs);
        long jitter = minD + (maxD > minD ? RNG.nextInt(maxD - minD + 1) : 0);

        perChatLastSentMs.put(dialogId, now + jitter);
        recentMinuteSends.addLast(now + jitter);
        return jitter;
    }

    private static String applySubtleVariation(String text) {
        if (text == null || text.isEmpty()) return "";
        if (RNG.nextBoolean()) {
            return text + "\u200B";
        }
        return text;
    }

    private static MessageObject findReplyToTop(MessageObject obj) {
        if (obj == null || obj.messageOwner == null || obj.messageOwner.reply_to == null) {
            return null;
        }
        int topId = obj.messageOwner.reply_to.reply_to_top_id != 0
                ? obj.messageOwner.reply_to.reply_to_top_id
                : obj.messageOwner.reply_to.reply_to_msg_id;
        if (topId == 0) return null;
        TLRPC.Message msg = new TLRPC.TL_message();
        msg.id = topId;
        msg.dialog_id = obj.getDialogId();
        return new MessageObject(UserConfig.selectedAccount, msg, false, false);
    }

    private static String extractAuthorSignature(TLRPC.Message msg) {
        if (msg == null) return null;
        if (!TextUtils.isEmpty(msg.post_author)) return msg.post_author.trim();
        if (msg.fwd_from != null && !TextUtils.isEmpty(msg.fwd_from.post_author)) return msg.fwd_from.post_author.trim();
        return null;
    }

    private static String buildSenderDisplayName(TLRPC.User sender) {
        if (sender != null) {
            String first = sender.first_name != null ? sender.first_name.trim() : "";
            String last = sender.last_name != null ? sender.last_name.trim() : "";
            String full = (first + " " + last).trim();
            if (!full.isEmpty()) return full;
            if (!TextUtils.isEmpty(sender.username)) return sender.username;
        }
        return "";
    }

    private void postMatchNotification(String chatTitle, String senderName, String ruleName, String draftReply, long dialogId, int msgId) {
        try {
            Context ctx = ApplicationLoader.applicationContext;
            if (ctx == null) return;
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(MATCH_CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(MATCH_CHANNEL_ID, "Nyxgram Keyword Match", NotificationManager.IMPORTANCE_DEFAULT);
                nm.createNotificationChannel(ch);
            }
            Intent intent = new Intent(ctx, LaunchActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
            PendingIntent pi = PendingIntent.getActivity(ctx, msgId, intent, flags);

            Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(ctx, MATCH_CHANNEL_ID)
                    : new Notification.Builder(ctx);
            Notification n = b.setSmallIcon(R.drawable.notification)
                    .setContentTitle("WTB Cocok: " + ruleName + " (" + chatTitle + ")")
                    .setContentText(senderName + " • Draft: " + draftReply)
                    .setStyle(new Notification.BigTextStyle().bigText("Dari: " + senderName + "\nDraft: " + draftReply))
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build();
            nm.notify((int) ((dialogId ^ msgId) & 0x7fffffff), n);
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }
}
