package app.nyxgram.ui;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.LinearLayout;

import app.nyxgram.autosend.AutoSendModels;
import app.nyxgram.autosend.AutoSendStore;
import app.nyxgram.autosend.NyxAutoSendService;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import tw.nekomimi.nekogram.helpers.PopupHelper;
import tw.nekomimi.nekogram.settings.BaseNekoSettingsActivity;

/**
 * Main Nyxgram Auto-Send settings screen.
 */
public class NyxAutoSendSettingsActivity extends BaseNekoSettingsActivity {

    private static final int EXPORT_DOCUMENT = 0x4e58;
    private static final int IMPORT_DOCUMENT = 0x4e59;
    private static final int MAX_BACKUP_BYTES = 1024 * 1024;

    private final int enabledRow = rowId++;
    private final int dryRunRow = rowId++;
    private final int bgKeepAliveRow = rowId++;
    private final int batteryOptRow = rowId++;

    private final int whitelistRow = rowId++;
    private final int rulesRow = rowId++;

    private final int strictWtbRow = rowId++;
    private final int paidPromoteRow = rowId++;
    private final int channelPostsOnlyRow = rowId++;
    private final int basewibGuardRow = rowId++;
    private final int subtleVariationRow = rowId++;
    private final int delayRow = rowId++;
    private final int rateLimitRow = rowId++;
    private final int cooldownRow = rowId++;

    private final int logsRow = rowId++;
    private final int exportRow = rowId++;
    private final int importRow = rowId++;
    private final int exportFileRow = rowId++;
    private final int importFileRow = rowId++;

    @Override
    protected String getActionBarTitle() {
        return "Nyxgram Auto-Send";
    }

    @Override
    protected String getKey() {
        return "nyx_autosend";
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        AutoSendModels.AutoSendConfig cfg = store.getConfigSnapshot();
        int wlCount = store.getWhitelistedChatIdsSnapshot().size();
        List<AutoSendModels.AutoSendRule> rules = store.getRulesSnapshot();
        int activeRules = 0;
        for (AutoSendModels.AutoSendRule r : rules) {
            if (r.enabled) activeRules++;
        }

        items.add(UItem.asHeader("Status & Background"));
        items.add(UItem.asCheck(enabledRow, "Aktifkan Nyxgram Auto-Send", "Pantau pesan masuk & balas otomatis sesuai keyword").setChecked(cfg.enabled));
        items.add(UItem.asCheck(dryRunRow, "Mode Notifikasi / Dry-Run", "Hanya tampilkan notifikasi & log tanpa kirim otomatis").setChecked(cfg.dryRunConfirmMode));
        items.add(UItem.asCheck(bgKeepAliveRow, "Jalan Terus di Background", "Pertahankan koneksi MTProto lewat Foreground Service").setChecked(cfg.backgroundKeepAlive));
        items.add(UItem.asButton(batteryOptRow, "Izin Baterai Background", isIgnoringBatteryOptimizations() ? "Bebas Pembatasan" : "Optimalkan"));
        items.add(UItem.asShadow("Agar tetap aktif saat aplikasi ditutup/layar mati, pastikan Nyxgram diizinkan berjalan tanpa batasan baterai."));

        items.add(UItem.asHeader("Grup & Aturan Keyword"));
        items.add(UItem.asButton(whitelistRow, R.drawable.msg_groups, "Grup Target (Whitelist)", wlCount + " grup"));
        items.add(UItem.asButton(rulesRow, R.drawable.msg_list, "Aturan Keyword & Template", activeRules + " / " + rules.size() + " aktif"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader("Filter WTBS & Anti-Spam"));
        items.add(UItem.asCheck(strictWtbRow, "Strict WTB Intent Filter", "Hanya balas pesan pembeli (WTB), tolak WTS/promo").setChecked(cfg.strictWtbFilter));
        items.add(UItem.asCheck(paidPromoteRow, "Deteksi Paid Promote", "Lewati iklan/katalog panjang secara otomatis").setChecked(cfg.paidPromoteDetection));
        items.add(UItem.asCheck(channelPostsOnlyRow, "Hanya Postingan Channel", "Khusus grup diskusi menfess, abaikan chat biasa").setChecked(cfg.channelPostsOnly));
        items.add(UItem.asCheck(basewibGuardRow, "Guard Harga @BASEWIB", "Tahan balasan di bawah harga minimal @BASEWIB").setChecked(cfg.basewibPriceGuardEnabled));
        items.add(UItem.asCheck(subtleVariationRow, "Variasi Teks Halus", "Sisipkan variasi ringan untuk mengurangi deteksi spam").setChecked(cfg.subtleTextVariation));
        items.add(UItem.asButton(delayRow, "Jeda Kirim Acak (Jitter)", (cfg.minDelayMs / 1000) + "–" + (cfg.maxDelayMs / 1000) + " detik"));
        items.add(UItem.asButton(rateLimitRow, "Batas Balasan / Menit", cfg.maxRepliesPerMinute + " / menit"));
        items.add(UItem.asButton(cooldownRow, "Cooldown per Grup", cfg.perChatCooldownSec + " detik"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader("Log & Cadangan"));
        items.add(UItem.asButton(logsRow, R.drawable.msg_log, "Log Aktivitas", store.getLogsSnapshot().size() + " catatan"));
        items.add(UItem.asButton(exportRow, R.drawable.msg_copy, "Export Aturan (Salin JSON)"));
        items.add(UItem.asButton(importRow, R.drawable.msg_download, "Import Aturan (Tempel JSON)"));
        items.add(UItem.asButton(exportFileRow, "Ekspor ke File JSON"));
        items.add(UItem.asButton(importFileRow, "Impor dari File JSON"));
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        AutoSendModels.AutoSendConfig cfg = store.getConfigSnapshot();
        int id = item.id;

        if (id == enabledRow) {
            cfg.enabled = !cfg.enabled;
            store.saveConfig(cfg);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(cfg.enabled);
            NyxAutoSendService.syncServiceState(getParentActivity());
        } else if (id == dryRunRow) {
            cfg.dryRunConfirmMode = !cfg.dryRunConfirmMode;
            store.saveConfig(cfg);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(cfg.dryRunConfirmMode);
        } else if (id == bgKeepAliveRow) {
            cfg.backgroundKeepAlive = !cfg.backgroundKeepAlive;
            store.saveConfig(cfg);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(cfg.backgroundKeepAlive);
            NyxAutoSendService.syncServiceState(getParentActivity());
        } else if (id == batteryOptRow) {
            requestBatteryOptimizationExemption();
        } else if (id == whitelistRow) {
            presentFragment(new NyxAutoSendWhitelistActivity());
        } else if (id == rulesRow) {
            presentFragment(new NyxAutoSendRulesActivity());
        } else if (id == strictWtbRow) {
            cfg.strictWtbFilter = !cfg.strictWtbFilter;
            store.saveConfig(cfg);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(cfg.strictWtbFilter);
        } else if (id == paidPromoteRow) {
            cfg.paidPromoteDetection = !cfg.paidPromoteDetection;
            store.saveConfig(cfg);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(cfg.paidPromoteDetection);
        } else if (id == channelPostsOnlyRow) {
            cfg.channelPostsOnly = !cfg.channelPostsOnly;
            store.saveConfig(cfg);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(cfg.channelPostsOnly);
        } else if (id == basewibGuardRow) {
            cfg.basewibPriceGuardEnabled = !cfg.basewibPriceGuardEnabled;
            store.saveConfig(cfg);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(cfg.basewibPriceGuardEnabled);
        } else if (id == subtleVariationRow) {
            cfg.subtleTextVariation = !cfg.subtleTextVariation;
            store.saveConfig(cfg);
            if (view instanceof TextCheckCell) ((TextCheckCell) view).setChecked(cfg.subtleTextVariation);
        } else if (id == delayRow) {
            List<String> options = Arrays.asList("1–3 detik", "2–5 detik", "3–7 detik", "5–10 detik");
            int[][] bounds = {{1000, 3000}, {2000, 5000}, {3000, 7000}, {5000, 10000}};
            int currentIdx = 1;
            for (int i = 0; i < bounds.length; i++) {
                if (cfg.minDelayMs == bounds[i][0] && cfg.maxDelayMs == bounds[i][1]) {
                    currentIdx = i;
                    break;
                }
            }
            PopupHelper.show(options, "Jeda Kirim Acak (Jitter)", currentIdx, this, null, idx -> {
                AutoSendModels.AutoSendConfig fresh = store.getConfigSnapshot();
                fresh.minDelayMs = bounds[idx][0];
                fresh.maxDelayMs = bounds[idx][1];
                store.saveConfig(fresh);
                listView.adapter.update(true);
            });
        } else if (id == rateLimitRow) {
            List<String> options = Arrays.asList("3 / menit", "5 / menit", "8 / menit", "12 / menit");
            int[] values = {3, 5, 8, 12};
            int currentIdx = 1;
            for (int i = 0; i < values.length; i++) {
                if (cfg.maxRepliesPerMinute == values[i]) currentIdx = i;
            }
            PopupHelper.show(options, "Batas Balasan / Menit", currentIdx, this, null, idx -> {
                AutoSendModels.AutoSendConfig fresh = store.getConfigSnapshot();
                fresh.maxRepliesPerMinute = values[idx];
                store.saveConfig(fresh);
                listView.adapter.update(true);
            });
        } else if (id == cooldownRow) {
            List<String> options = Arrays.asList("5 detik", "8 detik", "15 detik", "30 detik");
            int[] values = {5, 8, 15, 30};
            int currentIdx = 1;
            for (int i = 0; i < values.length; i++) {
                if (cfg.perChatCooldownSec == values[i]) currentIdx = i;
            }
            PopupHelper.show(options, "Cooldown per Grup", currentIdx, this, null, idx -> {
                AutoSendModels.AutoSendConfig fresh = store.getConfigSnapshot();
                fresh.perChatCooldownSec = values[idx];
                store.saveConfig(fresh);
                listView.adapter.update(true);
            });
        } else if (id == logsRow) {
            presentFragment(new NyxAutoSendLogsActivity());
        } else if (id == exportRow) {
            AndroidUtilities.addToClipboard(store.exportJson());
            BulletinFactory.of(this).createCopyLinkBulletin().show();
        } else if (id == importRow) {
            showImportDialog(store);
        } else if (id == exportFileRow || id == importFileRow) {
            openBackupPicker(id == exportFileRow);
        }
    }

    private void openBackupPicker(boolean export) {
        Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(export ? "application/json" : "*/*");
        if (export) {
            intent.putExtra(Intent.EXTRA_TITLE, "nyxgram-auto-send.json");
        }
        try {
            startActivityForResult(intent, export ? EXPORT_DOCUMENT : IMPORT_DOCUMENT);
        } catch (RuntimeException e) {
            FileLog.e(e);
            BulletinFactory.of(this).createErrorBulletin("Pemilih file tidak dapat dibuka").show();
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if ((requestCode != EXPORT_DOCUMENT && requestCode != IMPORT_DOCUMENT)
                || resultCode != Activity.RESULT_OK || data == null || data.getData() == null
                || getParentActivity() == null) {
            return;
        }

        ContentResolver resolver = getParentActivity().getContentResolver();
        Uri uri = data.getData();
        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        Utilities.globalQueue.postRunnable(() -> {
            try {
                if (requestCode == EXPORT_DOCUMENT) {
                    byte[] json = store.exportJson().getBytes(StandardCharsets.UTF_8);
                    if (json.length > MAX_BACKUP_BYTES) {
                        throw new IOException("Backup exceeds " + MAX_BACKUP_BYTES + " bytes");
                    }
                    try (OutputStream output = resolver.openOutputStream(uri, "wt")) {
                        if (output == null) throw new IOException("Document unavailable");
                        output.write(json);
                    }
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!isFinishing() && getParentActivity() != null) {
                            BulletinFactory.of(this).createSuccessBulletin("File konfigurasi disimpan").show();
                        }
                    });
                } else {
                    String json = readBackup(resolver, uri);
                    AndroidUtilities.runOnUIThread(() -> {
                        Context context = getParentActivity();
                        if (isFinishing() || context == null) return;
                        showDialog(new AlertDialog.Builder(context, resourcesProvider)
                                .setTitle("Impor konfigurasi Auto-Send")
                                .setMessage("Konfigurasi dari file akan diterapkan ke akun aktif. Termasuk status Auto-Send jika tersimpan di file.")
                                .setPositiveButton("Impor", (dialog, which) -> applyBackup(store, context, json))
                                .setNegativeButton("Batal", null)
                                .create());
                    });
                }
            } catch (IOException | RuntimeException e) {
                FileLog.e(e);
                AndroidUtilities.runOnUIThread(() -> {
                    if (!isFinishing() && getParentActivity() != null) {
                        String message = requestCode == EXPORT_DOCUMENT
                                ? "File gagal disimpan (maksimum 1 MB)"
                                : "File gagal dibaca (gunakan JSON UTF-8, maksimum 1 MB)";
                        BulletinFactory.of(this).createErrorBulletin(message).show();
                    }
                });
            }
        });
    }

    private static String readBackup(ContentResolver resolver, Uri uri) throws IOException {
        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) throw new IOException("Document unavailable");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (count > MAX_BACKUP_BYTES - bytes.size()) {
                    throw new IOException("Backup exceeds " + MAX_BACKUP_BYTES + " bytes");
                }
                bytes.write(buffer, 0, count);
            }
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
        }
    }

    private void showImportDialog(AutoSendStore store) {
        Context ctx = getParentActivity();
        if (ctx == null) return;
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(8), AndroidUtilities.dp(20), AndroidUtilities.dp(8));

        EditTextBoldCursor edit = new EditTextBoldCursor(ctx);
        edit.setHint("Tempel JSON hasil export di sini...");
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        edit.setHintTextColor(Theme.getColor(Theme.key_dialogTextHint, resourcesProvider));
        edit.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        edit.setCursorSize(AndroidUtilities.dp(20));
        edit.setCursorWidth(1.5f);
        edit.setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, resourcesProvider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourcesProvider),
                Theme.getColor(Theme.key_text_RedRegular, resourcesProvider)
        );
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        edit.setMinLines(4);
        edit.setMaxLines(8);
        container.addView(edit, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        AlertDialog.Builder b = new AlertDialog.Builder(ctx, resourcesProvider);
        b.setTitle("Import Konfigurasi JSON");
        b.setView(container);
        b.setPositiveButton("Import", (d, w) -> applyBackup(store, ctx, edit.getText().toString()));
        b.setNegativeButton("Batal", null);
        showDialog(b.create());
    }

    private void applyBackup(AutoSendStore store, Context context, String json) {
        if (store.importJson(json)) {
            NyxAutoSendService.syncServiceState(context);
            listView.adapter.update(true);
            BulletinFactory.of(this).createSuccessBulletin("Konfigurasi berhasil diimpor").show();
        } else {
            BulletinFactory.of(this).createErrorBulletin("Format cadangan Auto-Send tidak valid").show();
        }
    }

    private boolean isIgnoringBatteryOptimizations() {
        try {
            Context ctx = getParentActivity();
            if (ctx == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
        } catch (Throwable ignore) {
            return false;
        }
    }

    private void requestBatteryOptimizationExemption() {
        try {
            Context ctx = getParentActivity();
            if (ctx == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + ctx.getPackageName()));
            ctx.startActivity(intent);
        } catch (Throwable t) {
            FileLog.e(t);
            try {
                Context ctx = getParentActivity();
                if (ctx != null) {
                    ctx.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                }
            } catch (Throwable ignore) {
            }
        }
    }
}
