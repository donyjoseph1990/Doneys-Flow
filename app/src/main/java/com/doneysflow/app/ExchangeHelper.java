package com.doneysflow.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.Locale;

public class ExchangeHelper {
    public static final String[] OWNERSHIP_LIST = {
            "Select Ownership", "1st Owner", "2nd Owner",
            "3rd Owner", "4th+ Owner", "Company / Corporate"
    };

    public static void attachForm(
            final Activity act, final ThemeEngine.Palette p,
            LinearLayout parent, final boolean[] exRef,
            EditText[] outFields, final String[] ownerRef,
            String initModel, String initYear, String initKm,
            String initVal, String initOwn, String initRem) {

        final LinearLayout ynSlot = new LinearLayout(act);
        ynSlot.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams sLp = UiKit.fullWidthLp(act, 6);
        sLp.topMargin = UiKit.dp(act, 6);
        parent.addView(ynSlot, sLp);

        final LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 10),
                UiKit.dp(act, 12), UiKit.dp(act, 12));
        int bd = Color.argb(p.isLight ? 90 : 110,
                Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent));
        box.setBackground(UiKit.roundedRect(p.inputBg, bd,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));

        EditText etModel = UiKit.input(act, "Old car model / variant",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText etYear = UiKit.input(act, "e.g. 2019",
                InputType.TYPE_CLASS_NUMBER);
        etYear.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        EditText etKm = UiKit.input(act, "e.g. 45000",
                InputType.TYPE_CLASS_NUMBER);
        EditText etVal = UiKit.input(act, "Approx. value (optional)",
                InputType.TYPE_CLASS_TEXT);
        EditText etRem = UiKit.input(act,
                "Claims, insurance, damaged parts...",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etRem.setSingleLine(false);
        etRem.setMinLines(2);
        etRem.setGravity(Gravity.TOP | Gravity.START);

        etModel.setText(safe(initModel));
        etYear.setText(safe(initYear));
        etKm.setText(safe(initKm));
        etVal.setText(safe(initVal));
        etRem.setText(safe(initRem));

        outFields[0] = etModel;
        outFields[1] = etYear;
        outFields[2] = etKm;
        outFields[3] = etVal;
        outFields[4] = etRem;

        String cleanOwn = safe(initOwn);
        ownerRef[0] = cleanOwn;
        Spinner spOwn = buildOwnSpinner(act, p, ownerRef, cleanOwn);

        box.addView(UiKit.label(act, "Old Vehicle Model / Variant"),
                UiKit.fullWidthLp(act, 4));
        box.addView(etModel, UiKit.fullWidthLp(act, 8));

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout c1 = new LinearLayout(act);
        c1.setOrientation(LinearLayout.VERTICAL);
        c1.addView(UiKit.label(act, "Year"), UiKit.fullWidthLp(act, 4));
        c1.addView(etYear, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout c2 = new LinearLayout(act);
        c2.setOrientation(LinearLayout.VERTICAL);
        c2.addView(UiKit.label(act, "KM Driven"), UiKit.fullWidthLp(act, 4));
        c2.addView(etKm, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.rightMargin = UiKit.dp(act, 5);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.leftMargin = UiKit.dp(act, 5);
        row.addView(c1, lp1);
        row.addView(c2, lp2);
        box.addView(row, UiKit.fullWidthLp(act, 8));

        box.addView(UiKit.label(act, "Ownership"), UiKit.fullWidthLp(act, 4));
        box.addView(spOwn, UiKit.fullWidthLp(act, 8));
        box.addView(UiKit.label(act, "Approx. Exchange Value"),
                UiKit.fullWidthLp(act, 4));
        box.addView(etVal, UiKit.fullWidthLp(act, 8));
        box.addView(UiKit.label(act, "Claims / Insurance / Damage Remark"),
                UiKit.fullWidthLp(act, 4));
        box.addView(etRem, UiKit.fullWidthLp(act, 0));
        parent.addView(box, UiKit.fullWidthLp(act, 8));

        final Runnable[] bindRef = new Runnable[1];
        bindRef[0] = new Runnable() {
            @Override public void run() {
                ynSlot.removeAllViews();
                ynSlot.addView(EnquiryDialogs.buildYnRow(
                        act, p, "Vehicle Exchange", exRef[0],
                        new EnquiryDialogs.BoolCallback() {
                    @Override public void onChanged(boolean value) {
                        if (exRef[0] == value) return;
                        exRef[0] = value;
                        ynSlot.post(new Runnable() {
                            @Override public void run() { bindRef[0].run(); }
                        });
                    }
                }), UiKit.fullWidthLp(act, 0));
                box.setVisibility(exRef[0] ? View.VISIBLE : View.GONE);
            }
        };
        bindRef[0].run();
    }

    private static Spinner buildOwnSpinner(
            Activity act, final ThemeEngine.Palette p,
            final String[] ownerRef, String cur) {
        Spinner sp = new Spinner(act);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(
                act, android.R.layout.simple_spinner_item, OWNERSHIP_LIST) {
            @Override public View getView(int pos, View cv, ViewGroup par) {
                TextView tv = (TextView) super.getView(pos, cv, par);
                tv.setTextColor(pos == 0 ? p.muted : p.text);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                tv.setPadding(UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 11),
                        UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 11));
                return tv;
            }
            @Override public View getDropDownView(int pos, View cv, ViewGroup par) {
                TextView tv = (TextView) super.getDropDownView(pos, cv, par);
                tv.setTextColor(pos == 0 ? p.muted : p.text);
                tv.setBackgroundColor(p.card);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                tv.setPadding(UiKit.dp(getContext(), 14),
                        UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 14),
                        UiKit.dp(getContext(), 12));
                return tv;
            }
        };
        sp.setAdapter(ad);
        sp.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));
        for (int i = 1; i < OWNERSHIP_LIST.length; i++) {
            if (OWNERSHIP_LIST[i].equalsIgnoreCase(cur)) {
                sp.setSelection(i);
                break;
            }
        }
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(
                    AdapterView<?> parent, View view, int pos, long id) {
                ownerRef[0] = pos == 0 ? "" : OWNERSHIP_LIST[pos];
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        return sp;
    }

    public static String formatSummary(
            String model, String year, String km, String value) {
        return formatSummary(model, year, km, value, "", "");
    }

    public static String formatSummary(
            String model, String year, String km, String value,
            String ownership, String remark) {
        StringBuilder sb = new StringBuilder();
        appendPart(sb, safe(model));
        appendPart(sb, safe(year));
        appendPart(sb, safe(ownership));
        String k = safe(km);
        if (!k.isEmpty()) appendPart(sb, formatKm(k));
        String v = safe(value);
        if (!v.isEmpty()) appendPart(sb, "Est: " + v);
        String r = safe(remark);
        if (!r.isEmpty()) {
            if (sb.length() > 0) sb.append("\nNotes: ").append(r);
            else sb.append("Notes: ").append(r);
        }
        return sb.length() == 0 ? "Yes (details pending)" : sb.toString();
    }

    public static LinearLayout buildInfoBox(
            Activity act, ThemeEngine.Palette p, String summary) {
        LinearLayout b = new LinearLayout(act);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 7),
                UiKit.dp(act, 10), UiKit.dp(act, 7));
        int bd = Color.argb(p.isLight ? 90 : 110,
                Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent));
        b.setBackground(UiKit.roundedRect(p.inputBg, bd,
                UiKit.dp(act, 1), UiKit.dp(act, 10)));
        TextView lbl = new TextView(act);
        lbl.setText("EXCHANGE VEHICLE");
        lbl.setTextColor(p.accent);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        lbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        lbl.setLetterSpacing(0.06f);
        b.addView(lbl);
        TextView val = new TextView(act);
        val.setText(summary);
        val.setTextColor(p.text);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = UiKit.dp(act, 2);
        b.addView(val, vLp);
        return b;
    }

    private static String formatKm(String k) {
        if (k.toLowerCase(Locale.US).contains("km")) return k;
        String clean = k.replace(",", "").trim();
        if (clean.matches("[0-9]+")) {
            try {
                return NumberFormat.getNumberInstance(
                        new Locale("en", "IN")).format(Long.parseLong(clean)) + " km";
            } catch (Exception ignored) {}
        }
        return k + " km";
    }

    private static void appendPart(StringBuilder sb, String part) {
        if (part.isEmpty()) return;
        if (sb.length() > 0) sb.append(" \u2022 ");
        sb.append(part);
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
