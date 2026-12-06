package com.keyzan.nyxgram.ui;

import android.view.View;

import com.keyzan.nyxgram.autosend.AutoSendModels;
import com.keyzan.nyxgram.autosend.AutoSendStore;

import org.telegram.messenger.R;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import tw.nekomimi.nekogram.settings.BaseNekoSettingsActivity;

/**
 * Displays recent Auto-Send match, skip, and reply activity logs.
 */
public class NyxAutoSendLogsActivity extends BaseNekoSettingsActivity {

    private static final int CLEAR_LOGS_ROW = 1;
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault());

    @Override
    protected String getActionBarTitle() {
        return "Log Aktivitas Auto-Send";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        List<AutoSendModels.LogEntry> logs = store.getLogsSnapshot();

        items.add(UItem.asButton(CLEAR_LOGS_ROW, R.drawable.msg_delete, "Hapus Semua Log"));
        items.add(UItem.asShadow(null));

        if (logs.isEmpty()) {
            items.add(UItem.asHeader("Belum ada aktivitas tercatat"));
            return;
        }

        items.add(UItem.asHeader("150 Aktivitas Terakhir"));
        int id = 100;
        for (AutoSendModels.LogEntry entry : logs) {
            String timeStr = fmt.format(new Date(entry.timestampMs));
            String title = "[" + entry.type + "] " + entry.chatTitle + " (" + timeStr + ")";
            String sub = (entry.ruleName != null && !entry.ruleName.isEmpty() ? "[" + entry.ruleName + "] " : "")
                    + entry.senderName + ": " + entry.detail;
            items.add(UItem.asButtonSubtext(id++, R.drawable.msg_log, title, sub));
        }
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        if (item.id == CLEAR_LOGS_ROW) {
            AutoSendStore.getInstance(currentAccount).clearLogs();
            listView.adapter.update(true);
        }
    }
}
