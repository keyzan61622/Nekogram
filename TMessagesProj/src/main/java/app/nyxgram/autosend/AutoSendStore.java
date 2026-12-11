package app.nyxgram.autosend;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import com.google.gson.reflect.TypeToken;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Persistent per-account storage for Nyxgram Auto-Send config, rules, whitelisted groups, deduplication, and logs.
 */
public final class AutoSendStore {

    private static final String GLOBAL_PREFS = "nyx_autosend_global";
    private static final String KEY_ANY_BG_ACTIVE = "any_bg_active";
    private static final String KEY_CONFIG = "config_json";
    private static final String KEY_RULES = "rules_json";
    private static final String KEY_WHITELIST = "whitelist_json";
    private static final String KEY_WHITELIST_TITLES = "whitelist_titles_json";
    private static final String KEY_PROCESSED = "processed_keys";
    private static final String KEY_LOGS = "logs_json";

    private static final int MAX_PROCESSED_KEYS = 2000;
    private static final int MAX_LOGS = 150;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Gson BACKUP_GSON = GSON.newBuilder().setStrictness(Strictness.STRICT).create();
    private static final AutoSendStore[] INSTANCES = new AutoSendStore[UserConfig.MAX_ACCOUNT_COUNT];

    private final int currentAccount;
    private final SharedPreferences prefs;

    private AutoSendModels.AutoSendConfig config;
    private List<AutoSendModels.AutoSendRule> rules;
    private Set<Long> whitelistedChatIds;
    private Map<Long, String> whitelistTitles;
    private LinkedHashSet<String> processedKeys;
    private List<AutoSendModels.LogEntry> logs;

    public static AutoSendStore getInstance(int account) {
        if (account < 0 || account >= INSTANCES.length) {
            account = 0;
        }
        AutoSendStore inst = INSTANCES[account];
        if (inst == null) {
            synchronized (AutoSendStore.class) {
                inst = INSTANCES[account];
                if (inst == null) {
                    inst = new AutoSendStore(account);
                    INSTANCES[account] = inst;
                }
            }
        }
        return inst;
    }

    private AutoSendStore(int currentAccount) {
        this.currentAccount = currentAccount;
        Context ctx = ApplicationLoader.applicationContext;
        this.prefs = ctx.getSharedPreferences("nyx_autosend_acc_" + currentAccount, Context.MODE_PRIVATE);
        loadLocked();
    }

    private synchronized void loadLocked() {
        String cfgJson = prefs.getString(KEY_CONFIG, null);
        if (cfgJson != null) {
            try {
                config = GSON.fromJson(cfgJson, AutoSendModels.AutoSendConfig.class);
            } catch (Throwable ignore) {
            }
        }
        if (config == null) {
            config = new AutoSendModels.AutoSendConfig();
        }

        String rulesJson = prefs.getString(KEY_RULES, null);
        if (rulesJson != null) {
            try {
                Type t = new TypeToken<List<AutoSendModels.AutoSendRule>>() {}.getType();
                rules = GSON.fromJson(rulesJson, t);
            } catch (Throwable ignore) {
            }
        }
        if (rules == null) {
            rules = new ArrayList<>();
        }

        String wlJson = prefs.getString(KEY_WHITELIST, null);
        if (wlJson != null) {
            try {
                Type t = new TypeToken<Set<Long>>() {}.getType();
                whitelistedChatIds = GSON.fromJson(wlJson, t);
            } catch (Throwable ignore) {
            }
        }
        if (whitelistedChatIds == null) {
            whitelistedChatIds = new LinkedHashSet<>();
        } else {
            Set<Long> normalized = new LinkedHashSet<>();
            for (Long id : whitelistedChatIds) {
                if (id != null && id != 0L) {
                    normalized.add(AutoSendModels.normalizeDialogId(id));
                }
            }
            whitelistedChatIds = normalized;
        }

        String titlesJson = prefs.getString(KEY_WHITELIST_TITLES, null);
        if (titlesJson != null) {
            try {
                Type t = new TypeToken<Map<Long, String>>() {}.getType();
                whitelistTitles = GSON.fromJson(titlesJson, t);
            } catch (Throwable ignore) {
            }
        }
        if (whitelistTitles == null) {
            whitelistTitles = new HashMap<>();
        } else {
            Map<Long, String> normalizedTitles = new HashMap<>();
            for (Map.Entry<Long, String> entry : whitelistTitles.entrySet()) {
                if (entry.getKey() != null && entry.getKey() != 0L) {
                    normalizedTitles.put(AutoSendModels.normalizeDialogId(entry.getKey()), entry.getValue());
                }
            }
            whitelistTitles = normalizedTitles;
        }

        String procJson = prefs.getString(KEY_PROCESSED, null);
        if (procJson != null) {
            try {
                Type t = new TypeToken<LinkedHashSet<String>>() {}.getType();
                processedKeys = GSON.fromJson(procJson, t);
            } catch (Throwable ignore) {
            }
        }
        if (processedKeys == null) {
            processedKeys = new LinkedHashSet<>();
        }

        String logsJson = prefs.getString(KEY_LOGS, null);
        if (logsJson != null) {
            try {
                Type t = new TypeToken<List<AutoSendModels.LogEntry>>() {}.getType();
                logs = GSON.fromJson(logsJson, t);
            } catch (Throwable ignore) {
            }
        }
        if (logs == null) {
            logs = new ArrayList<>();
        }
    }

    public static boolean isBackgroundActiveAnyAccount() {
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null) return false;
        return ctx.getSharedPreferences(GLOBAL_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ANY_BG_ACTIVE, false);
    }

    public static void refreshGlobalBackgroundFlag() {
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null) return;
        boolean active = false;
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            if (!UserConfig.getInstance(i).isClientActivated()) continue;
            AutoSendModels.AutoSendConfig c = getInstance(i).getConfigSnapshot();
            if (c.enabled && c.backgroundKeepAlive) {
                active = true;
                break;
            }
        }
        ctx.getSharedPreferences(GLOBAL_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ANY_BG_ACTIVE, active)
                .apply();
    }

    public static int getTotalActiveWhitelistCount() {
        int count = 0;
        for (int i = 0; i < UserConfig.MAX_ACCOUNT_COUNT; i++) {
            if (!UserConfig.getInstance(i).isClientActivated()) continue;
            AutoSendStore store = getInstance(i);
            if (store.getConfigSnapshot().enabled) {
                count += store.getWhitelistedChatIdsSnapshot().size();
            }
        }
        return count;
    }

    public synchronized AutoSendModels.AutoSendConfig getConfigSnapshot() {
        return GSON.fromJson(GSON.toJson(config), AutoSendModels.AutoSendConfig.class);
    }

    public synchronized void saveConfig(AutoSendModels.AutoSendConfig newConfig) {
        if (newConfig == null) return;
        this.config = newConfig;
        prefs.edit().putString(KEY_CONFIG, GSON.toJson(this.config)).apply();
        refreshGlobalBackgroundFlag();
    }

    public synchronized List<AutoSendModels.AutoSendRule> getRulesSnapshot() {
        Type t = new TypeToken<List<AutoSendModels.AutoSendRule>>() {}.getType();
        return GSON.fromJson(GSON.toJson(rules), t);
    }

    public synchronized void saveRules(List<AutoSendModels.AutoSendRule> newRules) {
        this.rules = newRules == null ? new ArrayList<>() : new ArrayList<>(newRules);
        prefs.edit().putString(KEY_RULES, GSON.toJson(this.rules)).apply();
    }

    public synchronized void upsertRule(AutoSendModels.AutoSendRule rule) {
        if (rule == null) return;
        for (int i = 0; i < rules.size(); i++) {
            if (rules.get(i).id.equals(rule.id)) {
                rules.set(i, rule);
                saveRules(rules);
                return;
            }
        }
        rules.add(rule);
        saveRules(rules);
    }

    public synchronized void deleteRule(String ruleId) {
        if (ruleId == null) return;
        rules.removeIf(r -> ruleId.equals(r.id));
        saveRules(rules);
    }

    public synchronized Set<Long> getWhitelistedChatIdsSnapshot() {
        return new LinkedHashSet<>(whitelistedChatIds);
    }

    public synchronized Map<Long, String> getWhitelistTitlesSnapshot() {
        return new HashMap<>(whitelistTitles);
    }

    public synchronized boolean isGroupWhitelisted(long dialogId) {
        long norm = AutoSendModels.normalizeDialogId(dialogId);
        return whitelistedChatIds.contains(dialogId) || whitelistedChatIds.contains(norm);
    }

    public synchronized void setGroupWhitelisted(long dialogId, String title, boolean whitelisted) {
        long norm = AutoSendModels.normalizeDialogId(dialogId);
        if (norm == 0L) return;
        if (whitelisted) {
            whitelistedChatIds.add(norm);
            if (title != null && !title.trim().isEmpty()) {
                whitelistTitles.put(norm, title.trim());
            }
        } else {
            whitelistedChatIds.remove(dialogId);
            whitelistedChatIds.remove(norm);
            whitelistTitles.remove(dialogId);
            whitelistTitles.remove(norm);
        }
        prefs.edit()
                .putString(KEY_WHITELIST, GSON.toJson(whitelistedChatIds))
                .putString(KEY_WHITELIST_TITLES, GSON.toJson(whitelistTitles))
                .apply();
    }

    public synchronized boolean markMessageProcessedIfNew(long dialogId, int messageId) {
        String key = dialogId + ":" + messageId;
        if (processedKeys.contains(key)) {
            return false;
        }
        processedKeys.add(key);
        while (processedKeys.size() > MAX_PROCESSED_KEYS) {
            String oldest = processedKeys.iterator().next();
            processedKeys.remove(oldest);
        }
        prefs.edit().putString(KEY_PROCESSED, GSON.toJson(processedKeys)).apply();
        return true;
    }

    public synchronized void addLog(String type, long chatId, String chatTitle, int messageId, String senderName, String ruleName, String detail) {
        logs.add(0, new AutoSendModels.LogEntry(
                System.currentTimeMillis(),
                type,
                chatId,
                chatTitle,
                messageId,
                senderName,
                ruleName,
                detail
        ));
        if (logs.size() > MAX_LOGS) {
            logs = new ArrayList<>(logs.subList(0, MAX_LOGS));
        }
        prefs.edit().putString(KEY_LOGS, GSON.toJson(logs)).apply();
    }

    public synchronized List<AutoSendModels.LogEntry> getLogsSnapshot() {
        return Collections.unmodifiableList(new ArrayList<>(logs));
    }

    public synchronized void clearLogs() {
        logs.clear();
        prefs.edit().putString(KEY_LOGS, GSON.toJson(logs)).apply();
    }

    public static final class ExportBundle {
        public int version = 1;
        public AutoSendModels.AutoSendConfig config;
        public List<AutoSendModels.AutoSendRule> rules;
        public Set<Long> whitelistedChatIds;
        public Map<Long, String> whitelistTitles;
    }

    public synchronized String exportJson() {
        ExportBundle bundle = new ExportBundle();
        bundle.config = getConfigSnapshot();
        bundle.rules = getRulesSnapshot();
        bundle.whitelistedChatIds = getWhitelistedChatIdsSnapshot();
        bundle.whitelistTitles = getWhitelistTitlesSnapshot();
        return GSON.toJson(bundle);
    }

    public synchronized boolean importJson(String json) {
        if (json == null || json.trim().isEmpty()) return false;
        try {
            ExportBundle bundle = BACKUP_GSON.fromJson(json, ExportBundle.class);
            if (bundle == null || bundle.version != 1 || (bundle.config == null && bundle.rules == null
                    && bundle.whitelistedChatIds == null && bundle.whitelistTitles == null)) {
                return false;
            }
            if (bundle.rules != null) {
                Set<String> ruleIds = new LinkedHashSet<>();
                for (AutoSendModels.AutoSendRule rule : bundle.rules) {
                    if (rule == null || rule.id == null || rule.id.trim().isEmpty() || !ruleIds.add(rule.id)
                            || rule.name == null || rule.replyTemplate == null
                            || rule.positiveKeywords == null || rule.negativeKeywords == null) {
                        return false;
                    }
                }
            }
            SharedPreferences.Editor editor = prefs.edit();
            if (bundle.config != null) {
                editor.putString(KEY_CONFIG, GSON.toJson(bundle.config));
            }
            if (bundle.rules != null) {
                editor.putString(KEY_RULES, GSON.toJson(bundle.rules));
            }
            if (bundle.whitelistedChatIds != null) {
                Set<Long> normalized = new LinkedHashSet<>();
                for (Long id : bundle.whitelistedChatIds) {
                    if (id != null && id != 0L) {
                        normalized.add(AutoSendModels.normalizeDialogId(id));
                    }
                }
                bundle.whitelistedChatIds = normalized;
                editor.putString(KEY_WHITELIST, GSON.toJson(normalized));
            }
            if (bundle.whitelistTitles != null) {
                Map<Long, String> normalizedTitles = new HashMap<>();
                for (Map.Entry<Long, String> entry : bundle.whitelistTitles.entrySet()) {
                    if (entry.getKey() != null && entry.getKey() != 0L) {
                        normalizedTitles.put(AutoSendModels.normalizeDialogId(entry.getKey()), entry.getValue());
                    }
                }
                bundle.whitelistTitles = normalizedTitles;
                editor.putString(KEY_WHITELIST_TITLES, GSON.toJson(normalizedTitles));
            }
            editor.apply();
            if (bundle.config != null) config = bundle.config;
            if (bundle.rules != null) rules = bundle.rules;
            if (bundle.whitelistedChatIds != null) whitelistedChatIds = bundle.whitelistedChatIds;
            if (bundle.whitelistTitles != null) whitelistTitles = bundle.whitelistTitles;
            refreshGlobalBackgroundFlag();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
