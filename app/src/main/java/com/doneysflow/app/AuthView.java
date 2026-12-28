package com.doneysflow.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.Locale;

public class AuthView {
    public interface Listener {
        void onAuthSuccess(String userName);
    }

    public View build(
            final Context ctx, final UserDb db, final Listener listener) {
        final ThemeEngine.Palette p = ThemeEngine.current(ctx);
        final boolean[] isReg = {true};
        final String[] selCc = {"+91"};

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(p.bg);

        LinearLayout outer = new LinearLayout(ctx);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER_HORIZONTAL);
        outer.setPadding(UiKit.dp(ctx, 20), UiKit.dp(ctx, 32),
                UiKit.dp(ctx, 20), UiKit.dp(ctx, 32));
        scroll.addView(outer);

        TextView logo = new TextView(ctx);
        logo.setText("flow");
        logo.setTextColor(p.accent);
        logo.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        logo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 42f);
        logo.setLetterSpacing(0.12f);
        logo.setGravity(Gravity.CENTER);
        outer.addView(logo);

        TextView sub = new TextView(ctx);
        sub.setText("Doney's Flow  •  Showroom Workspace");
        sub.setTextColor(p.subtext);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sLp = UiKit.fullWidthLp(ctx, 22);
        sLp.topMargin = UiKit.dp(ctx, 4);
        outer.addView(sub, sLp);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(ctx, 18), UiKit.dp(ctx, 20),
                UiKit.dp(ctx, 18), UiKit.dp(ctx, 22));
        card.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(ctx, 1), UiKit.dp(ctx, 20)));
        outer.addView(card, UiKit.fullWidthLp(ctx, 0));

        LinearLayout tabBar = new LinearLayout(ctx);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        int p4 = UiKit.dp(ctx, 4);
        tabBar.setPadding(p4, p4, p4, p4);
        tabBar.setBackground(UiKit.roundedRect(p.inputBg, p.border,
                UiKit.dp(ctx, 1), UiKit.dp(ctx, 14)));
        card.addView(tabBar, UiKit.fullWidthLp(ctx, 18));

        final TextView tabReg = mkTab(ctx, "Register");
        final TextView tabLog = mkTab(ctx, "Login");
        tabBar.addView(tabReg, new LinearLayout.LayoutParams(
                0, UiKit.dp(ctx, 40), 1f));
        tabBar.addView(tabLog, new LinearLayout.LayoutParams(
                0, UiKit.dp(ctx, 40), 1f));

        final TextView tvHead = new TextView(ctx);
        tvHead.setTextColor(p.text);
        tvHead.setTypeface(Typeface.DEFAULT_BOLD);
        tvHead.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19.5f);
        card.addView(tvHead);

        final TextView tvDesc = new TextView(ctx);
        tvDesc.setTextColor(p.subtext);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams dLp = UiKit.fullWidthLp(ctx, 16);
        dLp.topMargin = UiKit.dp(ctx, 4);
        card.addView(tvDesc, dLp);

        final LinearLayout nameGrp = new LinearLayout(ctx);
        nameGrp.setOrientation(LinearLayout.VERTICAL);
        nameGrp.addView(UiKit.label(ctx, "Full Name *"));
        final EditText etName = UiKit.input(ctx, "Enter your name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameGrp.addView(etName, UiKit.fullWidthLp(ctx, 12));
        card.addView(nameGrp);

        card.addView(UiKit.label(ctx, "Country *"));
        final Spinner spCountry = countrySpinner(ctx, p);
        card.addView(spCountry, UiKit.fullWidthLp(ctx, 10));

        final EditText etOtherCc = UiKit.input(ctx, "Country code (e.g. +49)",
                InputType.TYPE_CLASS_PHONE);
        etOtherCc.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5)});
        etOtherCc.setVisibility(View.GONE);
        card.addView(etOtherCc, UiKit.fullWidthLp(ctx, 10));

        spCountry.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(
                    AdapterView<?> parent, View view, int pos, long id) {
                String c = AuthCloudHelper.COUNTRY_CODES[pos];
                selCc[0] = c;
                etOtherCc.setVisibility(c.isEmpty() ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        card.addView(UiKit.label(ctx, "Mobile Number (without country code) *"));
        final EditText etPhone = UiKit.input(ctx, "1234567890",
                InputType.TYPE_CLASS_NUMBER);
        etPhone.setFilters(new InputFilter[]{new InputFilter.LengthFilter(15)});
        card.addView(etPhone, UiKit.fullWidthLp(ctx, 12));

        card.addView(UiKit.label(ctx, "Email ID *"));
        final EditText etEmail = UiKit.input(ctx, "you@example.com",
                InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        card.addView(etEmail, UiKit.fullWidthLp(ctx, 8));

        final TextView tvErr = new TextView(ctx);
        tvErr.setTextColor(p.err);
        tvErr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        tvErr.setVisibility(View.GONE);
        card.addView(tvErr, UiKit.fullWidthLp(ctx, 10));

        final Button btn = UiKit.primaryButton(ctx, "Create Account");
        card.addView(btn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 50)));

        final Runnable refreshTabs = new Runnable() {
            @Override public void run() {
                if (isReg[0]) {
                    tabReg.setTextColor(EnquiryViews.onAccentColor(p.accent));
                    tabReg.setBackground(UiKit.roundedRect(p.accent, 0, 0,
                            UiKit.dp(ctx, 10)));
                    tabLog.setTextColor(p.subtext); tabLog.setBackground(null);
                    tvHead.setText("Create your account");
                    tvDesc.setText("Existing accounts auto-restore safely.");
                    nameGrp.setVisibility(View.VISIBLE);
                    btn.setText("Create Account");
                } else {
                    tabLog.setTextColor(EnquiryViews.onAccentColor(p.accent));
                    tabLog.setBackground(UiKit.roundedRect(p.accent, 0, 0,
                            UiKit.dp(ctx, 10)));
                    tabReg.setTextColor(p.subtext); tabReg.setBackground(null);
                    tvHead.setText("Welcome back");
                    tvDesc.setText("Login with your registered phone & email.");
                    nameGrp.setVisibility(View.GONE);
                    btn.setText("Login");
                }
                tvErr.setVisibility(View.GONE);
            }
        };
        refreshTabs.run();

        tabReg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { isReg[0] = true; refreshTabs.run(); }
        });
        tabLog.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { isReg[0] = false; refreshTabs.run(); }
        });

        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String name = etName.getText().toString().trim();
                String cc = selCc[0].isEmpty()
                        ? etOtherCc.getText().toString().trim() : selCc[0];
                if (cc.isEmpty()) cc = "+91";
                if (!cc.startsWith("+")) cc = "+" + cc;
                String rawPh = etPhone.getText().toString().trim();
                String fullPhone = AuthCloudHelper.formatPhone(cc, rawPh);
                String numOnly = fullPhone.contains(" ")
                        ? fullPhone.substring(fullPhone.indexOf(' ') + 1) : rawPh;
                String email = etEmail.getText().toString().trim()
                        .toLowerCase(Locale.US);

                if (isReg[0] && name.length() < 2) {
                    showErr(tvErr, "Enter your full name."); return;
                }
                if ("+91".equals(cc) && numOnly.length() != 10) {
                    showErr(tvErr, "Enter a valid 10-digit Indian mobile number.");
                    return;
                }
                if (numOnly.length() < 6) {
                    showErr(tvErr, "Enter a valid mobile number."); return;
                }
                if (TextUtils.isEmpty(email)
                        || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    showErr(tvErr, "Enter a valid Email ID."); return;
                }
                hideKb(ctx, v);
                tvErr.setVisibility(View.GONE);
                btn.setEnabled(false);
                btn.setText("Checking...");
                final boolean regMode = isReg[0];
                final String finalName = name;
                final String finalPhone = fullPhone;
                final String finalEmail = email;

                AuthCloudHelper.lookupAccountAsync(finalPhone, finalEmail,
                        new AuthCloudHelper.LookupCallback() {
                    @Override public void onResult(AuthCloudHelper.LookupResult res) {
                        btn.setEnabled(true);
                        refreshTabs.run();
                        handleLookup(ctx, db, p, listener, tvErr, regMode,
                                finalName, finalPhone, finalEmail, res);
                    }
                });
            }
        });
        return scroll;
    }

    private static void handleLookup(
            final Context ctx, final UserDb db, ThemeEngine.Palette p,
            final Listener listener, TextView tvErr, boolean isReg,
            final String name, final String fullPhone, final String email,
            AuthCloudHelper.LookupResult res) {
        String key = UserDb.computeOwnerKey(fullPhone, email);
        if (!res.networkOk) {
            if (AuthCloudHelper.isDeactivatedLocal(ctx, key)) {
                showErr(tvErr, "Account deactivated by Admin. Contact Admin.");
                return;
            }
            if (!isReg) {
                String loc = db.findUserName(fullPhone, email);
                if (loc != null) {
                    finishLogin(ctx, db, loc, fullPhone, email, listener);
                    return;
                }
            }
            showErr(tvErr, "Internet required to verify account. Try again.");
            return;
        }
        if (res.exactMatch && res.user != null) {
            if (!res.user.isActive) {
                AuthCloudHelper.markDeactivatedLocal(ctx, res.user.ownerKey, true);
                showErr(tvErr, "This account has been deactivated by Admin. "
                        + "Please contact your Admin.");
                return;
            }
            AuthCloudHelper.markDeactivatedLocal(ctx, res.user.ownerKey, false);
            if (isReg) {
                final AuthCloudHelper.CloudUser cu = res.user;
                new AlertDialog.Builder(ctx, EnquiryDialogs.dialogTheme(p))
                        .setTitle("Account Already Exists")
                        .setMessage("Welcome back, " + cu.name
                                + "! Your old data is safe in the cloud. "
                                + "Restore and log in without losing any data?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Restore & Login",
                                new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                finishLogin(ctx, db, cu.name, cu.phone,
                                        cu.email, listener);
                            }
                        }).show();
            } else {
                finishLogin(ctx, db, res.user.name, res.user.phone,
                        res.user.email, listener);
            }
            return;
        }
        if (res.emailTakenOtherPhone && res.user != null) {
            if (!res.user.isActive) {
                showErr(tvErr, "This account has been deactivated by Admin.");
            } else {
                showErr(tvErr, "Email is already registered with a different "
                        + "phone number. Use that number to login.");
            }
            return;
        }
        if (!isReg) {
            showErr(tvErr, "Account not found. Check country code, phone & email "
                    + "or tap Register.");
            return;
        }
        AuthCloudHelper.createNewUserAsync(name, fullPhone, email,
                new AuthCloudHelper.SaveCallback() {
            @Override public void onResult(boolean ok, String err) {
                if (ok) {
                    finishLogin(ctx, db, name, fullPhone, email, listener);
                } else {
                    showErr(tvErr, "Could not create account: " + err);
                }
            }
        });
    }

    private static void finishLogin(
            Context ctx, UserDb db, String name, String phone, String email,
            Listener listener) {
        db.registerUser(name, phone, email);
        db.saveSession(name, phone, email);
        if (listener != null) listener.onAuthSuccess(name);
    }

    private static Spinner countrySpinner(
            Context ctx, final ThemeEngine.Palette p) {
        Spinner sp = new Spinner(ctx);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(
                ctx, android.R.layout.simple_spinner_item,
                AuthCloudHelper.COUNTRY_LABELS) {
            @Override public View getView(int pos, View cv, ViewGroup par) {
                TextView tv = (TextView) super.getView(pos, cv, par);
                tv.setTextColor(p.text);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                tv.setPadding(UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 11),
                        UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 11));
                return tv;
            }
            @Override public View getDropDownView(int pos, View cv, ViewGroup par) {
                TextView tv = (TextView) super.getDropDownView(pos, cv, par);
                tv.setTextColor(p.text);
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
                UiKit.dp(ctx, 1), UiKit.dp(ctx, 12)));
        return sp;
    }

    private static TextView mkTab(Context ctx, String t) {
        TextView tv = new TextView(ctx);
        tv.setText(t);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private static void showErr(TextView tv, String msg) {
        tv.setText(msg);
        tv.setVisibility(View.VISIBLE);
    }

    private static void hideKb(Context ctx, View v) {
        InputMethodManager imm = (InputMethodManager) ctx
                .getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && v.getWindowToken() != null)
            imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }
}
