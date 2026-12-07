package app.nyxgram.ui;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import app.nyxgram.autosend.AutoSendModels;
import app.nyxgram.autosend.AutoSendStore;
import app.nyxgram.autosend.NyxAutoSendService;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import tw.nekomimi.nekogram.settings.BaseNekoSettingsActivity;

/**
 * Allows searching/selecting joined groups/channels or adding a manual Chat ID to the Auto-Send whitelist.
 */
public class NyxAutoSendWhitelistActivity extends BaseNekoSettingsActivity {

    private static final int ADD_MANUAL_ROW = 1;
    private static final int CHAT_BASE_ID = 100;

    private final ArrayList<Long> displayedDialogIds = new ArrayList<>();
    private final Map<Long, String> displayedTitles = new HashMap<>();
    private String searchQuery = "";

    @Override
    protected String getActionBarTitle() {
        return "Grup Target (Whitelist)";
    }

    @Override
    public View createView(Context context) {
        View fragmentView = super.createView(context);
        var menu = simpleActionBar.createMenu();
        createSearchItem(menu, new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
            @Override
            public void onSearchCollapse() {
                searchQuery = "";
                if (listView != null && listView.adapter != null) {
                    listView.adapter.update(true);
                }
            }

            @Override
            public void onSearchExpand() {
                if (listView != null && listView.adapter != null) {
                    listView.adapter.update(true);
                }
            }

            @Override
            public void onTextChanged(EditText editText) {
                searchQuery = editText.getText() != null ? editText.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
                if (listView != null && listView.adapter != null) {
                    listView.adapter.update(true);
                }
            }
        });
        return fragmentView;
    }

    private boolean matchesSearch(String title, String sub, long dialogId) {
        if (searchQuery == null || searchQuery.isEmpty()) {
            return true;
        }
        String t = title != null ? title.toLowerCase(Locale.ROOT) : "";
        String s = sub != null ? sub.toLowerCase(Locale.ROOT) : "";
        String idStr = String.valueOf(dialogId);
        return t.contains(searchQuery) || s.contains(searchQuery) || idStr.contains(searchQuery);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        Set<Long> whitelisted = store.getWhitelistedChatIdsSnapshot();
        Map<Long, String> savedTitles = store.getWhitelistTitlesSnapshot();

        displayedDialogIds.clear();
        displayedTitles.clear();

        if (searchQuery.isEmpty()) {
            items.add(UItem.asButton(ADD_MANUAL_ROW, R.drawable.msg_add, "Tambah Chat ID Manual"));
            items.add(UItem.asShadow("Centang grup/channel yang ingin dipantau Nyxgram Auto-Send (gunakan ikon cari di kanan atas untuk mencari grup):"));
        }

        items.add(UItem.asHeader(searchQuery.isEmpty() ? "Grup & Channel Akun Ini" : "Hasil Pencarian"));
        ArrayList<TLRPC.Dialog> allDialogs = getMessagesController().getAllDialogs();
        if (allDialogs != null) {
            for (TLRPC.Dialog d : allDialogs) {
                if (d == null || !DialogObject.isChatDialog(d.id)) continue;
                long chatId = -d.id;
                TLRPC.Chat chat = getMessagesController().getChat(chatId);
                if (chat == null) continue;
                String title = chat.title != null ? chat.title : ("Chat " + d.id);
                String uname = ChatObject.getPublicUsername(chat);
                String kind = (ChatObject.isChannel(chat) && !chat.megagroup) ? "Channel • " : "";
                String sub = kind + (uname != null && !uname.isEmpty() ? "@" + uname + " (" + d.id + ")" : ("ID: " + d.id));
                if (!matchesSearch(title, sub, d.id)) continue;
                int idx = displayedDialogIds.size();
                displayedDialogIds.add(d.id);
                displayedTitles.put(d.id, title);
                items.add(UItem.asCheck(CHAT_BASE_ID + idx, title, sub).setChecked(store.isGroupWhitelisted(d.id)));
            }
        }

        for (Long wlId : whitelisted) {
            if (!displayedTitles.containsKey(wlId)) {
                String title = savedTitles.containsKey(wlId) ? savedTitles.get(wlId) : ("Chat " + wlId);
                String sub = "ID: " + wlId;
                if (!matchesSearch(title, sub, wlId)) continue;
                int idx = displayedDialogIds.size();
                displayedDialogIds.add(wlId);
                displayedTitles.put(wlId, title);
                items.add(UItem.asCheck(CHAT_BASE_ID + idx, title, sub).setChecked(true));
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
            if (next && dialogId < 0) {
                TLRPC.Chat chat = getMessagesController().getChat(-dialogId);
                if (chat != null && ChatObject.isChannel(chat) && !chat.megagroup) {
                    TLRPC.ChatFull full = getMessagesController().getChatFull(-dialogId);
                    if (full != null && full.linked_chat_id != 0) {
                        long linkedDialogId = -full.linked_chat_id;
                        TLRPC.Chat linkedChat = getMessagesController().getChat(full.linked_chat_id);
                        String linkedTitle = linkedChat != null && linkedChat.title != null ? linkedChat.title : ("Discussion " + linkedDialogId);
                        if (!store.isGroupWhitelisted(linkedDialogId)) {
                            store.setGroupWhitelisted(linkedDialogId, linkedTitle, true);
                            listView.adapter.update(true);
                            BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, "Grup diskusi terkait (" + linkedTitle + ") juga ditambahkan ke whitelist").show();
                        }
                    } else {
                        BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, "Tips: Untuk menfess channel, pastikan grup diskusinya juga dicentang").show();
                    }
                }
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

        EditTextBoldCursor idInput = styleDialogEdit(new EditTextBoldCursor(ctx), "Contoh: -5900651458 atau -1005900651458", InputType.TYPE_CLASS_TEXT | InputType.TYPE_NUMBER_FLAG_SIGNED);
        box.addView(idInput, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        EditTextBoldCursor labelInput = styleDialogEdit(new EditTextBoldCursor(ctx), "Label grup (opsional)", InputType.TYPE_CLASS_TEXT);
        box.addView(labelInput, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 10, 0, 0));

        AlertDialog.Builder b = new AlertDialog.Builder(ctx, resourcesProvider);
        b.setTitle("Tambah Chat ID Whitelist");
        b.setView(box);
        b.setPositiveButton("Simpan", (d, w) -> {
            try {
                long rawId = Long.parseLong(idInput.getText().toString().trim());
                long normId = AutoSendModels.normalizeDialogId(rawId);
                if (normId == 0L) {
                    BulletinFactory.of(this).createErrorBulletin("Chat ID tidak valid").show();
                    return;
                }
                String lbl = labelInput.getText().toString().trim();
                store.setGroupWhitelisted(normId, lbl.isEmpty() ? ("Chat " + normId) : lbl, true);
                NyxAutoSendService.syncServiceState(ctx);
                listView.adapter.update(true);
            } catch (Throwable t) {
                BulletinFactory.of(this).createErrorBulletin("Chat ID harus berupa angka").show();
            }
        });
        b.setNegativeButton("Batal", null);
        showDialog(b.create());
    }

    private EditTextBoldCursor styleDialogEdit(EditTextBoldCursor ed, String hint, int inputType) {
        ed.setHint(hint);
        ed.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        ed.setHintTextColor(Theme.getColor(Theme.key_dialogTextHint, resourcesProvider));
        ed.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        ed.setCursorSize(AndroidUtilities.dp(20));
        ed.setCursorWidth(1.5f);
        ed.setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, resourcesProvider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourcesProvider),
                Theme.getColor(Theme.key_text_RedRegular, resourcesProvider)
        );
        ed.setInputType(inputType);
        return ed;
    }
}
