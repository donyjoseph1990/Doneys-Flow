package com.doneysflow.app;

import android.content.Context;
import android.graphics.Color;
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
        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(UiKit.COL_BG);

        LinearLayout outer = new LinearLayout(ctx);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER_HORIZONTAL);
        outer.setPadding(UiKit.dp(ctx, 22), UiKit.dp(ctx, 32), UiKit.dp(ctx, 22), UiKit.dp(ctx, 36));
        scroll.addView(outer);

        TextView logo = new TextView(ctx);
        logo.setText("flow");
        logo.setTextColor(UiKit.COL_CYAN);
        logo.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        logo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 42f);
        logo.setLetterSpacing(0.1f);
        logo.setGravity(Gravity.CENTER);
        outer.addView(logo);

        TextView sub = new TextView(ctx);
        sub.setText("Doney's Flow • Showroom Workspace");
        sub.setTextColor(UiKit.COL_SUBTEXT);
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
        card.setBackground(UiKit.roundedRect(UiKit.COL_CARD, UiKit.COL_BORDER, UiKit.dp(ctx, 1), UiKit.dp(ctx, 22)));
        outer.addView(card, UiKit.fullWidthLp(ctx, 0));

        LinearLayout tabBar = new LinearLayout(ctx);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        int p4 = UiKit.dp(ctx, 4);
        tabBar.setPadding(p4, p4, p4, p4);
        tabBar.setBackground(UiKit.roundedRect(UiKit.COL_INPUT_BG, UiKit.COL_INPUT_BORDER, UiKit.dp(ctx, 1), UiKit.dp(ctx, 14)));
        card.addView(tabBar, UiKit.fullWidthLp(ctx, 20));

        final TextView tabReg = UiKit.tabItem(ctx, "Register");
        final TextView tabLog = UiKit.tabItem(ctx, "Login");
        tabBar.addView(tabReg, new LinearLayout.LayoutParams(0, UiKit.dp(ctx, 40), 1f));
        tabBar.addView(tabLog, new LinearLayout.LayoutParams(0, UiKit.dp(ctx, 40), 1f));

        final TextView tvTitle = new TextView(ctx);
        tvTitle.setTextColor(UiKit.COL_TEXT);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        card.addView(tvTitle);

        final TextView tvDesc = new TextView(ctx);
        tvDesc.setTextColor(UiKit.COL_SUBTEXT);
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
        phoneRow.setBackground(UiKit.roundedRect(UiKit.COL_INPUT_BG, UiKit.COL_INPUT_BORDER, UiKit.dp(ctx, 1), UiKit.dp(ctx, 14)));
        phoneRow.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 2), UiKit.dp(ctx, 12), UiKit.dp(ctx, 2));

        final EditText etCode = new EditText(ctx);
        etCode.setText("+91");
        etCode.setTextColor(UiKit.COL_CYAN);
        etCode.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        etCode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        etCode.setBackground(null);
        etCode.setInputType(InputType.TYPE_CLASS_PHONE);
        etCode.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5)});
        etCode.setPadding(UiKit.dp(ctx, 2), UiKit.dp(ctx, 13), UiKit.dp(ctx, 6), UiKit.dp(ctx, 13));
        phoneRow.addView(etCode, new LinearLayout.LayoutParams(UiKit.dp(ctx, 56), ViewGroup.LayoutParams.WRAP_CONTENT));

        View sep = new View(ctx);
        sep.setBackgroundColor(UiKit.COL_INPUT_BORDER);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 1), UiKit.dp(ctx, 22));
        sepLp.rightMargin = UiKit.dp(ctx, 10);
        phoneRow.addView(sep, sepLp);

        final EditText etPhone = new EditText(ctx);
        etPhone.setHint("Mobile number");
        etPhone.setHintTextColor(Color.parseColor("#475569"));
        etPhone.setTextColor(UiKit.COL_TEXT);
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
        tvNote.setText("Email is used only for Doney's Flow app & user-related mails.");
        tvNote.setTextColor(UiKit.COL_MUTED);
        tvNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        card.addView(tvNote, UiKit.fullWidthLp(ctx, 14));

        final TextView tvErr = new TextView(ctx);
        tvErr.setTextColor(UiKit.COL_ERR);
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
                    tvDesc.setText("Enter your name, phone number & email to get started.");
                    nameBox.setVisibility(View.VISIBLE);
                    btnAction.setText("Create Account");
                } else {
                    tvTitle.setText("Welcome back");
                    tvDesc.setText("Login with your registered phone number & email.");
                    nameBox.setVisibility(View.GONE);
                    btnAction.setText("Login to Dashboard");
                }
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
                String name = etName.getText().toString().trim();
                String cc = etCode.getText().toString().trim();
                if (cc.isEmpty()) cc = "+91";
                if (!cc.startsWith("+")) cc = "+" + cc;
                String rawPhone = etPhone.getText().toString().replaceAll("[^0-9]", "");
                String email = etEmail.getText().toString().trim();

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

                String fullPhone = cc + " " + rawPhone;
                if (isRegister) {
                    db.registerUser(name, fullPhone, email);
                    db.saveSession(name, fullPhone, email);
                    listener.onAuthSuccess(name);
                } else {
                    String savedName = db.findUserName(fullPhone, email);
                    if (savedName == null) {
                        tvErr.setText("Account not found. Please switch to Register to create one.");
                        tvErr.setVisibility(View.VISIBLE);
                        return;
                    }
                    db.saveSession(savedName, fullPhone, email);
                    listener.onAuthSuccess(savedName);
                }
            }
        });

        return scroll;
    }
}
