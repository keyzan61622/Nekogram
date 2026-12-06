package com.keyzan.nyxgram.ui;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.LinearLayout;

import com.keyzan.nyxgram.autosend.AutoSendStore;
import com.keyzan.nyxgram.autosend.NyxAutoSendService;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import tw.nekomimi.nekogram.settings.BaseNekoSettingsActivity;

/**
 * Allows selecting joined groups/channels or adding a manual Chat ID to the Auto-Send whitelist.
 */
public class NyxAutoSendWhitelistActivity extends BaseNekoSettingsActivity {

    private static final int ADD_MANUAL_ROW = 1;
    private static final int CHAT_BASE_ID = 100;

    private final ArrayList<Long> displayedDialogIds = new ArrayList<>();
    private final Map<Long, String> displayedTitles = new HashMap<>();

    @Override
    protected String getActionBarTitle() {
        return "Grup Target (Whitelist)";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        Set<Long> whitelisted = store.getWhitelistedChatIdsSnapshot();
        Map<Long, String> savedTitles = store.getWhitelistTitlesSnapshot();

        displayedDialogIds.clear();
        displayedTitles.clear();

        items.add(UItem.asButton(ADD_MANUAL_ROW, R.drawable.msg_add, "Tambah Chat ID Manual"));
        items.add(UItem.asShadow("Centang grup/channel yang ingin dipantau Nyxgram Auto-Send:"));

        items.add(UItem.asHeader("Grup & Channel Akun Ini"));
        ArrayList<TLRPC.Dialog> allDialogs = getMessagesController().getAllDialogs();
        if (allDialogs != null) {
            for (TLRPC.Dialog d : allDialogs) {
                if (d == null || !DialogObject.isChatDialog(d.id)) continue;
                long chatId = -d.id;
                TLRPC.Chat chat = getMessagesController().getChat(chatId);
                if (chat == null) continue;
                String title = chat.title != null ? chat.title : ("Chat " + d.id);
                String uname = ChatObject.getPublicUsername(chat);
                String sub = uname != null && !uname.isEmpty() ? "@" + uname : ("ID: " + d.id);
                int idx = displayedDialogIds.size();
                displayedDialogIds.add(d.id);
                displayedTitles.put(d.id, title);
                items.add(UItem.asCheck(CHAT_BASE_ID + idx, title, sub).setChecked(whitelisted.contains(d.id)));
            }
        }

        for (Long wlId : whitelisted) {
            if (!displayedTitles.containsKey(wlId)) {
                String title = savedTitles.containsKey(wlId) ? savedTitles.get(wlId) : ("Chat " + wlId);
                int idx = displayedDialogIds.size();
                displayedDialogIds.add(wlId);
                displayedTitles.put(wlId, title);
                items.add(UItem.asCheck(CHAT_BASE_ID + idx, title, "ID: " + wlId).setChecked(true));
            }
        }
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        if (item.id == ADD_MANUAL_ROW) {
            showManualAddDialog(store);
            return;
        }
        int idx = item.id - CHAT_BASE_ID;
        if (idx >= 0 && idx < displayedDialogIds.size()) {
            long dialogId = displayedDialogIds.get(idx);
            String title = displayedTitles.get(dialogId);
            boolean next = !store.isGroupWhitelisted(dialogId);
            store.setGroupWhitelisted(dialogId, title, next);
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(next);
            }
            NyxAutoSendService.syncServiceState(getParentActivity());
        }
    }

    private void showManualAddDialog(AutoSendStore store) {
        Context ctx = getParentActivity();
        if (ctx == null) return;
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(8), AndroidUtilities.dp(20), AndroidUtilities.dp(8));

        EditTextBoldCursor idInput = new EditTextBoldCursor(ctx);
        idInput.setHint("Contoh: -1001234567890");
        idInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_NUMBER_FLAG_SIGNED);
        box.addView(idInput, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        EditTextBoldCursor labelInput = new EditTextBoldCursor(ctx);
        labelInput.setHint("Label grup (opsional)");
        box.addView(labelInput, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 10, 0, 0));

        AlertDialog.Builder b = new AlertDialog.Builder(ctx, resourcesProvider);
        b.setTitle("Tambah Chat ID Whitelist");
        b.setView(box);
        b.setPositiveButton("Simpan", (d, w) -> {
            try {
                long id = Long.parseLong(idInput.getText().toString().trim());
                if (id >= 0) id = -id;
                String lbl = labelInput.getText().toString().trim();
                store.setGroupWhitelisted(id, lbl.isEmpty() ? ("Chat " + id) : lbl, true);
                NyxAutoSendService.syncServiceState(ctx);
                listView.adapter.update(true);
            } catch (Throwable t) {
                BulletinFactory.of(this).createErrorBulletin("Chat ID harus berupa angka").show();
            }
        });
        b.setNegativeButton("Batal", null);
        showDialog(b.create());
    }
}
