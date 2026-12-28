package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.NumberFormat;
import java.util.Locale;

public class EmiCalculatorDialog {
    public static void show(final Activity act) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12),
                UiKit.dp(act, 18), UiKit.dp(act, 14));
        sv.addView(form);

        final EditText etPrice = numInput(act, "e.g. 1200000", "1200000", false);
        final EditText etDown = numInput(act, "Down payment", "200000", false);
        final EditText etExch = numInput(act, "Old car exchange value (0 if none)",
                "0", false);
        final EditText etRate = numInput(act, "Interest % p.a.", "8.9", true);
        final EditText etYears = numInput(act, "Years (e.g. 5)", "5", true);

        LinearLayout resBox = new LinearLayout(act);
        resBox.setOrientation(LinearLayout.VERTICAL);
        resBox.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12),
                UiKit.dp(act, 14), UiKit.dp(act, 12));
        int bg = Color.argb(p.isLight ? 24 : 42, Color.red(p.accent),
                Color.green(p.accent), Color.blue(p.accent));
        resBox.setBackground(UiKit.roundedRect(bg, p.accent,
                UiKit.dp(act, 1), UiKit.dp(act, 14)));

        final TextView tvEmi = new TextView(act);
        tvEmi.setTextColor(p.accent);
        tvEmi.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f);
        tvEmi.setTypeface(Typeface.DEFAULT_BOLD);
        resBox.addView(tvEmi);

        final TextView tvBreak = new TextView(act);
        tvBreak.setTextColor(p.text);
        tvBreak.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        LinearLayout.LayoutParams bLp = UiKit.fullWidthLp(act, 0);
        bLp.topMargin = UiKit.dp(act, 6);
        resBox.addView(tvBreak, bLp);

        form.addView(resBox, UiKit.fullWidthLp(act, 12));
        addField(act, form, "On-Road Vehicle Price (\u20B9)", etPrice);
        addField(act, form, "Down Payment (\u20B9)", etDown);

        HorizontalScrollView dpHs = new HorizontalScrollView(act);
        dpHs.setHorizontalScrollBarEnabled(false);
        LinearLayout dpRow = new LinearLayout(act);
        dpRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] pcts = {10, 20, 25, 30};
        for (int i = 0; i < pcts.length; i++) {
            final int pct = pcts[i];
            TextView ch = EnquiryViews.outlinedChip(act, p, pct + "%",
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    long pr = Math.round(parse(etPrice));
                    etDown.setText(String.valueOf(Math.round(pr * pct / 100.0)));
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(act, 6);
            dpRow.addView(ch, lp);
        }
        dpHs.addView(dpRow);
        LinearLayout.LayoutParams hsLp = UiKit.fullWidthLp(act, 8);
        hsLp.topMargin = UiKit.dp(act, 6);
        form.addView(dpHs, hsLp);

        addField(act, form, "Exchange Value Deduction (\u20B9)", etExch);
        addField(act, form, "Interest Rate (% per annum)", etRate);
        addField(act, form, "Loan Tenure (Years)", etYears);

        HorizontalScrollView yrHs = new HorizontalScrollView(act);
        yrHs.setHorizontalScrollBarEnabled(false);
        LinearLayout yrRow = new LinearLayout(act);
        yrRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] yrs = {3, 4, 5, 7};
        for (int i = 0; i < yrs.length; i++) {
            final int y = yrs[i];
            TextView ch = EnquiryViews.outlinedChip(act, p, y + " Yrs",
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    etYears.setText(String.valueOf(y));
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(act, 6);
            yrRow.addView(ch, lp);
        }
        yrHs.addView(yrRow);
        LinearLayout.LayoutParams yLp = UiKit.fullWidthLp(act, 6);
        yLp.topMargin = UiKit.dp(act, 6);
        form.addView(yrHs, yLp);

        final String[] lastQuote = {""};
        final Runnable calc = new Runnable() {
            @Override public void run() {
                double price = Math.max(0, parse(etPrice));
                double down = Math.max(0, parse(etDown));
                double exch = Math.max(0, parse(etExch));
                double rate = Math.max(0, parse(etRate));
                double years = Math.max(0.5, parse(etYears));
                double principal = Math.max(0, price - down - exch);
                int months = Math.max(1, (int) Math.round(years * 12.0));
                double r = rate / 1200.0;
                double emi;
                if (principal <= 0) {
                    emi = 0;
                } else if (r <= 0) {
                    emi = principal / months;
                } else {
                    double pow = Math.pow(1.0 + r, months);
                    emi = principal * r * pow / (pow - 1.0);
                }
                double totalPay = emi * months;
                double totalInt = Math.max(0, totalPay - principal);
                tvEmi.setText(inr(emi) + " / month");
                tvBreak.setText("Loan Amount: " + inr(principal)
                        + "  •  " + months + " months\n"
                        + "Total Interest: " + inr(totalInt) + "\n"
                        + "Total Payable: " + inr(totalPay));
                lastQuote[0] = "Car Loan EMI Estimate\n"
                        + "On-Road Price: " + inr(price) + "\n"
                        + "Down Payment: " + inr(down) + "\n"
                        + (exch > 0 ? "Exchange Value: " + inr(exch) + "\n" : "")
                        + "Loan Amount: " + inr(principal) + "\n"
                        + "Rate: " + rate + "% p.a. | Tenure: "
                        + months + " months\n"
                        + "Monthly EMI: " + inr(emi) + "\n"
                        + "Total Interest: " + inr(totalInt) + "\n"
                        + "Total Payable: " + inr(totalPay);
            }
        };
        TextWatcher tw = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { calc.run(); }
        };
        etPrice.addTextChangedListener(tw);
        etDown.addTextChangedListener(tw);
        etExch.addTextChangedListener(tw);
        etRate.addTextChangedListener(tw);
        etYears.addTextChangedListener(tw);
        calc.run();

        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Car Loan EMI Calculator")
                .setView(sv)
                .setNeutralButton("Copy Quote",
                        new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        ClipboardManager cm = (ClipboardManager) act
                                .getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText(
                                    "EMI Quote", lastQuote[0]));
                        }
                        Toast.makeText(act, "EMI quote copied",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Close", null)
                .setPositiveButton("Share WhatsApp",
                        new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Intent i = new Intent(Intent.ACTION_SEND);
                        i.setType("text/plain");
                        i.putExtra(Intent.EXTRA_TEXT, lastQuote[0]);
                        i.setPackage("com.whatsapp.w4b");
                        try {
                            act.startActivity(i);
                        } catch (ActivityNotFoundException ex) {
                            Toast.makeText(act,
                                    "WhatsApp Business not installed",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                }).create();
        dlg.show();
    }

    private static EditText numInput(
            Activity a, String hint, String def, boolean dec) {
        int tp = InputType.TYPE_CLASS_NUMBER
                | (dec ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0);
        EditText et = UiKit.input(a, hint, tp);
        et.setText(def);
        return et;
    }

    private static void addField(
            Activity a, LinearLayout parent, String lbl, View v) {
        TextView tv = UiKit.label(a, lbl);
        LinearLayout.LayoutParams lp = UiKit.fullWidthLp(a, 4);
        lp.topMargin = UiKit.dp(a, 8);
        parent.addView(tv, lp);
        parent.addView(v, UiKit.fullWidthLp(a, 0));
    }

    private static double parse(EditText et) {
        try {
            String t = et.getText().toString().replace(",", "").trim();
            return t.isEmpty() ? 0 : Double.parseDouble(t);
        } catch (Exception e) { return 0; }
    }

    private static String inr(double v) {
        NumberFormat nf = NumberFormat.getNumberInstance(
                new Locale("en", "IN"));
        return "\u20B9" + nf.format(Math.round(v));
    }
}
