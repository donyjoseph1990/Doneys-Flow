package com.doneysflow.app;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class AuthView {
    public interface Listener {
        void onAuthSuccess(String userName);
    }

    private boolean isRegister = true;

    public View build(final Context ctx, final UserDb db, final Listener listener) {
        final ThemeEngine.Palette p = ThemeEngine.current(ctx);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(p.bg);

        LinearLayout outer = new LinearLayout(ctx);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER_HORIZONTAL);
        outer.setPadding(UiKit.dp(ctx, 22), UiKit.dp(ctx, 32), UiKit.dp(ctx, 22), UiKit.dp(ctx, 36));
        scroll.addView(outer);

        TextView logo = new TextView(ctx);
        logo.setText("flow");
        logo.setTextColor(p.accent);
        logo.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        logo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 42f);
        logo.setLetterSpacing(0.1f);
        logo.setGravity(Gravity.CENTER);
        outer.addView(logo);

        TextView sub = new TextView(ctx);
        sub.setText("Doney's Flow • Cloud Synced Workspace");
        sub.setTextColor(p.subtext);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = UiKit.dp(ctx, 4);
        subLp.bottomMargin = UiKit.dp(ctx, 24);
        outer.addView(sub, subLp);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(ctx, 20), UiKit.dp(ctx, 22), UiKit.dp(ctx, 20), UiKit.dp(ctx, 24));
        card.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(ctx, 1), UiKit.dp(ctx, 22)));
        outer.addView(card, UiKit.fullWidthLp(ctx, 0));

        LinearLayout tabBar = new LinearLayout(ctx);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        int p4 = UiKit.dp(ctx, 4);
        tabBar.setPadding(p4, p4, p4, p4);
        tabBar.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(ctx, 1), UiKit.dp(ctx, 14)));
        card.addView(tabBar, UiKit.fullWidthLp(ctx, 20));

        final TextView tabReg = UiKit.tabItem(ctx, "Register");
        final TextView tabLog = UiKit.tabItem(ctx, "Login");
        tabBar.addView(tabReg, new LinearLayout.LayoutParams(0, UiKit.dp(ctx, 40), 1f));
        tabBar.addView(tabLog, new LinearLayout.LayoutParams(0, UiKit.dp(ctx, 40), 1f));

        final TextView tvTitle = new TextView(ctx);
        tvTitle.setTextColor(p.text);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        card.addView(tvTitle);

        final TextView tvDesc = new TextView(ctx);
        tvDesc.setTextColor(p.subtext);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        LinearLayout.LayoutParams dLp = UiKit.fullWidthLp(ctx, 18);
        dLp.topMargin = UiKit.dp(ctx, 4);
        card.addView(tvDesc, dLp);

        final LinearLayout nameBox = new LinearLayout(ctx);
        nameBox.setOrientation(LinearLayout.VERTICAL);
        nameBox.addView(UiKit.label(ctx, "Full Name *"));
        final EditText etName = UiKit.input(ctx, "Enter your full name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameBox.addView(etName, UiKit.fullWidthLp(ctx, 14));
        card.addView(nameBox);

        card.addView(UiKit.label(ctx, "Phone Number *"));
        LinearLayout phoneRow = new LinearLayout(ctx);
        phoneRow.setOrientation(LinearLayout.HORIZONTAL);
        phoneRow.setGravity(Gravity.CENTER_VERTICAL);
        phoneRow.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(ctx, 1), UiKit.dp(ctx, 14)));
        phoneRow.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 2), UiKit.dp(ctx, 12), UiKit.dp(ctx, 2));

        final EditText etCode = new EditText(ctx);
        etCode.setText("+91");
        etCode.setTextColor(p.accent);
        etCode.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        etCode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        etCode.setBackground(null);
        etCode.setInputType(InputType.TYPE_CLASS_PHONE);
        etCode.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5)});
        etCode.setPadding(UiKit.dp(ctx, 2), UiKit.dp(ctx, 13), UiKit.dp(ctx, 6), UiKit.dp(ctx, 13));
        phoneRow.addView(etCode, new LinearLayout.LayoutParams(UiKit.dp(ctx, 56), ViewGroup.LayoutParams.WRAP_CONTENT));

        View sep = new View(ctx);
        sep.setBackgroundColor(p.inputBorder);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 1), UiKit.dp(ctx, 22));
        sepLp.rightMargin = UiKit.dp(ctx, 10);
        phoneRow.addView(sep, sepLp);

        final EditText etPhone = new EditText(ctx);
        etPhone.setHint("Mobile number");
        etPhone.setHintTextColor(p.muted);
        etPhone.setTextColor(p.text);
        etPhone.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        etPhone.setBackground(null);
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        etPhone.setFilters(new InputFilter[]{new InputFilter.LengthFilter(15)});
        etPhone.setPadding(UiKit.dp(ctx, 2), UiKit.dp(ctx, 13), UiKit.dp(ctx, 4), UiKit.dp(ctx, 13));
        phoneRow.addView(etPhone, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(phoneRow, UiKit.fullWidthLp(ctx, 14));

        card.addView(UiKit.label(ctx, "Email ID *"));
        final EditText etEmail = UiKit.input(ctx, "you@example.com",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        card.addView(etEmail, UiKit.fullWidthLp(ctx, 6));

        TextView tvNote = new TextView(ctx);
        tvNote.setText("Same Phone + Email logs you into your synced data on any device.");
        tvNote.setTextColor(p.muted);
        tvNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        card.addView(tvNote, UiKit.fullWidthLp(ctx, 14));

        final TextView tvErr = new TextView(ctx);
        tvErr.setTextColor(p.err);
        tvErr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvErr.setVisibility(View.GONE);
        card.addView(tvErr, UiKit.fullWidthLp(ctx, 12));

        final Button btnAction = UiKit.primaryButton(ctx, "Create Account");
        card.addView(btnAction, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 52)));

        final Runnable updateUi = new Runnable() {
            @Override
            public void run() {
                UiKit.styleTab(ctx, tabReg, isRegister);
                UiKit.styleTab(ctx, tabLog, !isRegister);
                if (isRegister) {
                    tvTitle.setText("Create your account");
                    tvDesc.setText("Enter your name, phone number & email to sync across devices.");
                    nameBox.setVisibility(View.VISIBLE);
                    btnAction.setText("Create Account");
                } else {
                    tvTitle.setText("Welcome back");
                    tvDesc.setText("Login with your registered phone number & email on any device.");
                    nameBox.setVisibility(View.GONE);
                    btnAction.setText("Login to Dashboard");
                }
                btnAction.setEnabled(true);
                tvErr.setVisibility(View.GONE);
            }
        };
        updateUi.run();

        tabReg.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isRegister = true;
                updateUi.run();
            }
        });
        tabLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isRegister = false;
                updateUi.run();
            }
        });

        btnAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String name = etName.getText().toString().trim();
                String cc = etCode.getText().toString().trim();
                if (cc.isEmpty()) cc = "+91";
                if (!cc.startsWith("+")) cc = "+" + cc;
                String rawPhone = etPhone.getText().toString().replaceAll("[^0-9]", "");
                final String email = etEmail.getText().toString().trim();

                if (isRegister && name.length() < 2) {
                    tvErr.setText("Please enter your full name.");
                    tvErr.setVisibility(View.VISIBLE);
                    return;
                }
                if (rawPhone.length() < 8) {
                    tvErr.setText("Phone number is required (minimum 8 digits).");
                    tvErr.setVisibility(View.VISIBLE);
                    return;
                }
                if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    tvErr.setText("Please enter a valid Email ID.");
                    tvErr.setVisibility(View.VISIBLE);
                    return;
                }

                final String fullPhone = cc + " " + rawPhone;
                if (isRegister) {
                    db.registerUser(name, fullPhone, email);
                    db.saveSession(name, fullPhone, email);
                    CloudSync.upsertUserAsync(name, fullPhone, email);
                    listener.onAuthSuccess(name);
                } else {
                    String savedName = db.findUserName(fullPhone, email);
                    if (savedName != null) {
                        db.saveSession(savedName, fullPhone, email);
                        listener.onAuthSuccess(savedName);
                        return;
                    }
                    // Not on this device yet — check Supabase cloud account!
                    btnAction.setEnabled(false);
                    btnAction.setText("Checking cloud account...");
                    tvErr.setVisibility(View.GONE);
                    CloudSync.lookupUser(fullPhone, email, new CloudSync.UserLookupCallback() {
                        @Override
                        public void onResult(boolean found, String cloudName, String errorMsg) {
                            btnAction.setEnabled(true);
                            btnAction.setText("Login to Dashboard");
                            if (found && cloudName != null && !cloudName.isEmpty()) {
                                db.registerUser(cloudName, fullPhone, email);
                                db.saveSession(cloudName, fullPhone, email);
                                listener.onAuthSuccess(cloudName);
                            } else if (errorMsg != null) {
                                tvErr.setText("Could not reach cloud (" + errorMsg + "). Check internet or Register.");
                                tvErr.setVisibility(View.VISIBLE);
                            } else {
                                tvErr.setText("Account not found. Switch to Register to create one.");
                                tvErr.setVisibility(View.VISIBLE);
                            }
                        }
                    });
                }
            }
        });

        return scroll;
    }
}
