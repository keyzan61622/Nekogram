package app.nyxgram.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.InputType;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import app.nyxgram.autosend.AutoSendModels;
import app.nyxgram.autosend.AutoSendStore;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.List;

import tw.nekomimi.nekogram.settings.BaseNekoSettingsActivity;

/**
 * CRUD editor screen for Nyxgram Auto-Send keyword rules and reply templates.
 */
public class NyxAutoSendRulesActivity extends BaseNekoSettingsActivity {

    private static final int ADD_RULE_ROW = 1;
    private static final int RULE_BASE_ID = 100;

    private List<AutoSendModels.AutoSendRule> currentRules = new ArrayList<>();

    @Override
    protected String getActionBarTitle() {
        return "Aturan Keyword & Template";
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        AutoSendStore store = AutoSendStore.getInstance(currentAccount);
        currentRules = store.getRulesSnapshot();

        items.add(UItem.asButton(ADD_RULE_ROW, R.drawable.msg_add, "Tambah Aturan Keyword Baru"));
        items.add(UItem.asShadow("Tap aturan untuk edit. Tekan lama aturan untuk hapus atau aktif/nonaktifkan."));

        items.add(UItem.asHeader("Daftar Aturan (" + currentRules.size() + ")"));
        for (int i = 0; i < currentRules.size(); i++) {
            AutoSendModels.AutoSendRule r = currentRules.get(i);
            String state = r.enabled ? "[ON] " : "[OFF] ";
            String sub = r.matchAllWtb
                    ? "Mode Serba-Serbi (Semua WTB)"
                    : "Positif: " + AutoSendModels.joinKeywordsCsv(r.positiveKeywords);
            if (!r.negativeKeywords.isEmpty()) {
                sub += " | Negatif: " + AutoSendModels.joinKeywordsCsv(r.negativeKeywords);
            }
            items.add(UItem.asButtonSubtext(RULE_BASE_ID + i, R.drawable.msg_list, state + r.name, sub));
        }
        items.add(UItem.asShadow("Placeholder template: {sender}, {product_name}, {price}"));
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ADD_RULE_ROW) {
            showRuleEditorDialog(null);
            return;
        }
        int idx = item.id - RULE_BASE_ID;
        if (idx >= 0 && idx < currentRules.size()) {
            showRuleEditorDialog(currentRules.get(idx));
        }
    }

    @Override
    protected boolean onItemLongClick(UItem item, View view, int position, float x, float y) {
        int idx = item.id - RULE_BASE_ID;
        if (idx >= 0 && idx < currentRules.size()) {
            AutoSendModels.AutoSendRule r = currentRules.get(idx);
            Context ctx = getParentActivity();
            if (ctx == null) return false;
            AlertDialog.Builder b = new AlertDialog.Builder(ctx, resourcesProvider);
            b.setTitle(r.name);
            String[] opts = {r.enabled ? "Nonaktifkan" : "Aktifkan", "Edit", "Hapus Aturan"};
            b.setItems(opts, (d, which) -> {
                AutoSendStore store = AutoSendStore.getInstance(currentAccount);
                if (which == 0) {
                    r.enabled = !r.enabled;
                    store.upsertRule(r);
                    listView.adapter.update(true);
                } else if (which == 1) {
                    showRuleEditorDialog(r);
                } else if (which == 2) {
                    store.deleteRule(r.id);
                    listView.adapter.update(true);
                }
            });
            showDialog(b.create());
            return true;
        }
        return super.onItemLongClick(item, view, position, x, y);
    }

    private void showRuleEditorDialog(AutoSendModels.AutoSendRule existing) {
        Context ctx = getParentActivity();
        if (ctx == null) return;

        ScrollView scroll = new ScrollView(ctx);
        LinearLayout form = new LinearLayout(ctx);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(8), AndroidUtilities.dp(20), AndroidUtilities.dp(8));
        scroll.addView(form);

        EditTextBoldCursor nameEd = addField(ctx, form, "Nama Produk / Aturan (mis: Canva Pro)", existing != null ? existing.name : "", InputType.TYPE_CLASS_TEXT);
        EditTextBoldCursor posEd = addField(ctx, form, "Keyword Positif (mis. twitter / twt, Disney+)", existing != null ? AutoSendModels.joinKeywordsCsv(existing.positiveKeywords) : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditTextBoldCursor negEd = addField(ctx, form, "Keyword Negatif / Pengecualian (pisah koma, opsional)", existing != null ? AutoSendModels.joinKeywordsCsv(existing.negativeKeywords) : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditTextBoldCursor tmplEd = addField(ctx, form, "Template Balasan (pakai {sender}, {product_name}, {price})", existing != null ? existing.replyTemplate : "Ready {product_name} kak {sender}, silakan DM ya!", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditTextBoldCursor priceEd = addField(ctx, form, "Harga Angka (opsional, mis: 15000)", existing != null && existing.productPrice > 0 ? String.valueOf((long) existing.productPrice) : "", InputType.TYPE_CLASS_NUMBER);
        EditTextBoldCursor catEd = addField(ctx, form, "Kategori (opsional, mis: Telegram Premium / Canva)", existing != null ? existing.productCategory : "", InputType.TYPE_CLASS_TEXT);

        CheckBox serbaCheck = new CheckBox(ctx);
        serbaCheck.setText("Mode Toko Serba-Serbi (Cocokkan semua pesan WTB)");
        serbaCheck.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        serbaCheck.setButtonTintList(ColorStateList.valueOf(Theme.getColor(Theme.key_checkboxSquareBackground, resourcesProvider)));
        serbaCheck.setChecked(existing != null && existing.matchAllWtb);
        form.addView(serbaCheck, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));

        CheckBox activeCheck = new CheckBox(ctx);
        activeCheck.setText("Aturan Aktif");
        activeCheck.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        activeCheck.setButtonTintList(ColorStateList.valueOf(Theme.getColor(Theme.key_checkboxSquareBackground, resourcesProvider)));
        activeCheck.setChecked(existing == null || existing.enabled);
        form.addView(activeCheck, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 0, 0));

        AlertDialog.Builder b = new AlertDialog.Builder(ctx, resourcesProvider);
        b.setTitle(existing == null ? "Tambah Aturan Keyword" : "Edit Aturan Keyword");
        b.setView(scroll);
        b.setPositiveButton("Simpan", (d, w) -> {
            String name = nameEd.getText().toString().trim();
            if (name.isEmpty()) {
                nameEd.setError("Nama aturan wajib diisi");
                nameEd.requestFocus();
                return;
            }
            List<String> pos = AutoSendModels.parsePositiveKeywords(posEd.getText().toString());
            if (pos.isEmpty() && !serbaCheck.isChecked()) {
                posEd.setError("Isi keyword positif atau aktifkan Mode Serba-Serbi");
                posEd.requestFocus();
                return;
            }
            for (String keyword : pos) {
                if (keyword.codePointCount(0, keyword.length()) < 2
                        && (existing == null || !existing.positiveKeywords.contains(keyword))) {
                    posEd.setError("Keyword “" + keyword + "” terlalu pendek. Gunakan minimal 2 karakter.");
                    posEd.requestFocus();
                    return;
                }
            }
            double price = 0.0;
            try {
                String pStr = priceEd.getText().toString().trim();
                if (!pStr.isEmpty()) price = Double.parseDouble(pStr);
            } catch (Throwable ignore) {
            }
            AutoSendModels.AutoSendRule rule = existing != null ? existing : new AutoSendModels.AutoSendRule();
            rule.name = name;
            rule.positiveKeywords = pos;
            rule.negativeKeywords = AutoSendModels.parseKeywordsCsv(negEd.getText().toString());
            rule.replyTemplate = tmplEd.getText().toString();
            rule.productPrice = price;
            rule.productCategory = catEd.getText().toString().trim();
            rule.matchAllWtb = serbaCheck.isChecked();
            rule.enabled = activeCheck.isChecked();
            AutoSendStore.getInstance(currentAccount).upsertRule(rule);
            listView.adapter.update(true);
            d.dismiss();
        });
        b.setNegativeButton("Batal", (d, w) -> d.dismiss());
        AlertDialog editor = b.create();
        editor.setDismissDialogByButtons(false);
        showDialog(editor);
    }

    private EditTextBoldCursor addField(Context ctx, LinearLayout parent, String hint, String value, int inputType) {
        EditTextBoldCursor ed = new EditTextBoldCursor(ctx);
        ed.setHint(hint);
        ed.setText(value);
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
        parent.addView(ed, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 0, 6));
        return ed;
    }
}
