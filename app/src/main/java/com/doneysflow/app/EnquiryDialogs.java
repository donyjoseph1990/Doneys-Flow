package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class EnquiryDialogs {
    public static final String[] STATUS_LIST = {"Hot", "Warm", "Cold", "Booked", "Delivered", "Lost"};
    public static final String[] SUB_STATUS_LIST = {
            "Select Status",
            "Appointment Confirmation",
            "TD Scheduled",
            "TD Done",
            "Evaluation Scheduled",
            "Evaluation Done",
            "Finance Checking",
            "Finance Approved",
            "Competition",
            "Ready to Book",
            "Lost",
            "Dropped",
            "Postponed"
    };

    public static final String[] ACTIVITY_LIST = {
            "Select Activity",
            "Sample 1",
            "Sample 2",
            "Sample 3"
    };

    public static List<String> buildOptionList(String[] base, String placeholder, String current) {
        List<String> out = new ArrayList<String>(Arrays.asList(base));
        String cur = current == null ? "" : current.trim();
        if (!cur.isEmpty() && !placeholder.equalsIgnoreCase(cur)) {
            boolean found = false;
            for (int i = 0; i < out.size(); i++) {
                if (out.get(i).equalsIgnoreCase(cur)) { found = true; break; }
            }
            if (!found) out.add(1, cur);
        }
        return out;
    }

    public static String selSubStatus(Spinner sp, List<String> opts) {
        int pos = sp.getSelectedItemPosition();
        if (pos <= 0 || pos >= opts.size()) return "";
        String v = opts.get(pos);
        return "Select Status".equalsIgnoreCase(v) ? "" : v;
    }

    public static String selActivity(Spinner sp, List<String> opts) {
        int pos = sp.getSelectedItemPosition();
        if (pos <= 0 || pos >= opts.size()) return "";
        String v = opts.get(pos);
        return "Select Activity".equalsIgnoreCase(v) ? "" : v;
    }

    private static final String CUSTOM_VEHICLE_OPT = "Custom / Type manually...";

    public interface BoolCallback {
        void onChanged(boolean value);
    }

    public static int dialogTheme(ThemeEngine.Palette p) {
        return p.isLight
                ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Dialog_Alert;
    }

    public static void dialPhone(Activity act, String raw) {
        String clean = raw == null ? "" : raw.replaceAll("[^+0-9]", "");
        if (clean.isEmpty()) {
            toast(act, "No phone number saved");
            return;
        }
        try {
            act.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + clean)));
        } catch (ActivityNotFoundException ex) {
            toast(act, "No dialer app available");
        }
    }

    public static int waBg(ThemeEngine.Palette p) {
        return Color.argb(p.isLight ? 28 : 44, 37, 211, 102);
    }

    public static int waFg(ThemeEngine.Palette p) {
        return Color.parseColor(p.isLight ? "#15803D" : "#4ADE80");
    }

    public static void openWhatsApp(Activity act, String raw, String body) {
        String in = raw == null ? "" : raw.trim();
        boolean hasPlus = in.startsWith("+");
        String digits = in.replaceAll("[^0-9]", "");
        if (digits.startsWith("00")) {
            digits = digits.substring(2);
            hasPlus = true;
        }
        if (!hasPlus && digits.length() == 11 && digits.startsWith("0")) {
            digits = "91" + digits.substring(1);
        } else if (!hasPlus && digits.length() == 10) {
            digits = "91" + digits;
        }
        if (digits.length() < 8) {
            toast(act, "No valid phone number saved");
            return;
        }
        String encBody = "";
        if (body != null && !body.trim().isEmpty()) {
            try {
                encBody = java.net.URLEncoder.encode(
                        body.trim(), "UTF-8").replace("+", "%20");
            } catch (Exception ignored) {
            }
        }
        String q = encBody.isEmpty() ? "" : "&text=" + encBody;
        String[] urls = {
                "whatsapp://send?phone=" + digits + q,
                "https://api.whatsapp.com/send?phone=" + digits + q,
                "https://wa.me/" + digits
                        + (encBody.isEmpty() ? "" : "?text=" + encBody)
        };
        for (int i = 0; i < urls.length; i++) {
            try {
                Intent intent = new Intent(
                        Intent.ACTION_VIEW, Uri.parse(urls[i]));
                intent.setPackage("com.whatsapp.w4b");
                act.startActivity(intent);
                return;
            } catch (ActivityNotFoundException ignored) {
            }
        }
        toast(act, "WhatsApp Business not installed");
    }

    public static void confirmDelete(final Activity act, final EnquiryStore store,
                                     final Enquiry e, final Runnable onDeleted) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        final AlertDialog dlg = new AlertDialog.Builder(act, dialogTheme(p))
                .setTitle("Delete Enquiry?")
                .setMessage("Remove " + e.name + " (" + e.code + ") and its follow-up history?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        store.delete(e.id);
                        toast(act, "Enquiry deleted");
                        if (onDeleted != null) onDeleted.run();
                    }
                })
                .create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.err);
            }
        });
        dlg.show();
    }

    public static void showEnquiryDialog(final Activity act, final EnquiryStore store,
                                         final CatalogStore catalog, final Enquiry existing,
                                         final Runnable onSaved) {
        showEnquiryDialog(act, store, catalog, existing, "", "", "", onSaved);
    }

    public static void showEnquiryDialog(final Activity act, final EnquiryStore store,
                                         final CatalogStore catalog, final Enquiry existing,
                                         String preName, String prePhone, String preCity,
                                         final Runnable onSaved) {
        final boolean isEdit = existing != null;
        final String origName = isEdit ? existing.name : "";
        final String origPhone = isEdit ? existing.phone : "";
        final ThemeEngine.Palette p = ThemeEngine.current(act);

        final ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12), UiKit.dp(act, 18), UiKit.dp(act, 28));
        sv.addView(form);

        final EditText etName = UiKit.input(act, "Customer full name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etPhone = UiKit.input(act, "Mobile number", InputType.TYPE_CLASS_PHONE);

        final Spinner spVehicle = new Spinner(act);
        spVehicle.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        final EditText etModelCustom = UiKit.input(act, "Type car model / variant",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        final Spinner spStatus = styledSpinner(act, p, Arrays.asList(STATUS_LIST), isEdit ? existing.status : "Warm");
        final EditText etRemark = UiKit.input(act, "Customer remarks (Malayalam supported)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etRemark.setSingleLine(false);
        etRemark.setMinLines(2);
        etRemark.setGravity(Gravity.TOP | Gravity.START);
        final EditText etCity = UiKit.input(act, "City (optional)", InputType.TYPE_CLASS_TEXT);

        final Spinner spSource = new Spinner(act);
        spSource.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        final Spinner spFinance = new Spinner(act);
        spFinance.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));

        final EditText etBudget = UiKit.input(act, "Budget (optional)", InputType.TYPE_CLASS_TEXT);

        if (isEdit) {
            etName.setText(existing.name);
            etPhone.setText(existing.phone);
            etRemark.setText(existing.remark);
            etCity.setText(existing.city);
            etBudget.setText(existing.budget);
        } else {
            if (preName != null && !preName.isEmpty()) etName.setText(preName);
            if (prePhone != null && !prePhone.isEmpty()) etPhone.setText(prePhone);
            if (preCity != null && !preCity.isEmpty()) etCity.setText(preCity);
        }

        final List<String> vehOptions = new ArrayList<>();
        final Runnable bindVehicles = new Runnable() {
            @Override
            public void run() {
                String keepSel = spVehicle.getSelectedItem() != null ? spVehicle.getSelectedItem().toString() : "";
                if (keepSel.isEmpty() && isEdit) keepSel = existing.model;

                vehOptions.clear();
                vehOptions.addAll(catalog.getVehicleDropdownLabels());
                vehOptions.add(CUSTOM_VEHICLE_OPT);

                bindSpinnerAdapter(act, p, spVehicle, vehOptions);

                if (vehOptions.size() == 1) {
                    spVehicle.setVisibility(View.GONE);
                    etModelCustom.setVisibility(View.VISIBLE);
                    if (isEdit && etModelCustom.getText().toString().trim().isEmpty()) {
                        etModelCustom.setText(existing.model);
                    }
                } else {
                    spVehicle.setVisibility(View.VISIBLE);
                    int matchIdx = indexOfIgnoreCase(vehOptions, keepSel);
                    if (matchIdx >= 0 && !CUSTOM_VEHICLE_OPT.equals(vehOptions.get(matchIdx))) {
                        spVehicle.setSelection(matchIdx);
                        etModelCustom.setVisibility(View.GONE);
                    } else if (isEdit && !existing.model.isEmpty()) {
                        spVehicle.setSelection(vehOptions.size() - 1);
                        etModelCustom.setVisibility(View.VISIBLE);
                        if (etModelCustom.getText().toString().trim().isEmpty()) {
                            etModelCustom.setText(existing.model);
                        }
                    } else {
                        spVehicle.setSelection(0);
                        etModelCustom.setVisibility(View.GONE);
                    }
                }
            }
        };
        bindVehicles.run();

        spVehicle.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (pos >= 0 && pos < vehOptions.size() && CUSTOM_VEHICLE_OPT.equals(vehOptions.get(pos))) {
                    etModelCustom.setVisibility(View.VISIBLE);
                } else {
                    etModelCustom.setVisibility(View.GONE);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        final List<String> sourceOptions = new ArrayList<>();
        final Runnable bindSources = new Runnable() {
            @Override
            public void run() {
                String current = spSource.getSelectedItem() != null
                        ? spSource.getSelectedItem().toString()
                        : (isEdit ? existing.source : "");
                sourceOptions.clear();
                sourceOptions.addAll(catalog.getOptionLabels(CatalogStore.KIND_SOURCE));
                if (!current.isEmpty() && indexOfIgnoreCase(sourceOptions, current) < 0) {
                    sourceOptions.add(current);
                }
                bindSpinnerAdapter(act, p, spSource, sourceOptions);
                int idx = indexOfIgnoreCase(sourceOptions, current);
                if (idx >= 0) spSource.setSelection(idx);
            }
        };
        bindSources.run();

        final List<String> financeOptions = new ArrayList<>();
        final Runnable bindFinance = new Runnable() {
            @Override
            public void run() {
                String current = spFinance.getSelectedItem() != null
                        ? spFinance.getSelectedItem().toString()
                        : (isEdit ? existing.finance : "");
                financeOptions.clear();
                financeOptions.addAll(catalog.getOptionLabels(CatalogStore.KIND_FINANCE));
                if (!current.isEmpty() && indexOfIgnoreCase(financeOptions, current) < 0) {
                    financeOptions.add(current);
                }
                bindSpinnerAdapter(act, p, spFinance, financeOptions);
                int idx = indexOfIgnoreCase(financeOptions, current);
                if (idx >= 0) spFinance.setSelection(idx);
            }
        };
        bindFinance.run();

        final String[] fuRef = {isEdit && !existing.followUpDate.isEmpty()
                ? existing.followUpDate : EnquiryStore.todayIso()};
        final String[] nextRef = {isEdit
                ? existing.nextFollowUpDate : EnquiryStore.addDaysIso(EnquiryStore.todayIso(), 2)};
        final boolean[] tdRef = {isEdit && existing.testDrive};
        final boolean[] favRef = {isEdit && existing.favorite};

        final TextView fuBtn = dateButton(act, p, EnquiryStore.formatDate(fuRef[0]));
        fuBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate(act, p, fuRef[0], fuBtn, fuRef);
            }
        });

        final TextView nextBtn = dateButton(act, p,
                nextRef[0].isEmpty() ? "Pick date" : EnquiryStore.formatDate(nextRef[0]));
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String base = nextRef[0].isEmpty() ? EnquiryStore.todayIso() : nextRef[0];
                pickDate(act, p, base, nextBtn, nextRef);
            }
        });

        addField(act, form, "Customer Name *", etName);
        addField(act, form, "Phone Number *", etPhone);

        addFieldHeaderWithAction(act, p, form, "Car Model / Variant *", "+ Add Vehicle", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CatalogViews.showVehicleDialog(act, catalog, null, new CatalogViews.VehicleSavedCb() {
                    @Override
                    public void onSaved(String displayLabel) {
                        bindVehicles.run();
                        int idx = indexOfIgnoreCase(vehOptions, displayLabel);
                        if (idx >= 0) {
                            spVehicle.setVisibility(View.VISIBLE);
                            spVehicle.setSelection(idx);
                            etModelCustom.setVisibility(View.GONE);
                        }
                    }
                });
            }
        });
        form.addView(spVehicle, UiKit.fullWidthLp(act, 6));
        form.addView(etModelCustom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addField(act, form, "Follow-up Date", fuBtn);
        addField(act, form, "Current Stage", spStatus);
        final String initSubEnq = (isEdit && existing.subStatus != null
                && !existing.subStatus.trim().isEmpty())
                ? existing.subStatus.trim() : "Select Status";
        final List<String> subOptsEnq = new java.util.ArrayList<String>(
                Arrays.asList(SUB_STATUS_LIST));
        if (!"Select Status".equals(initSubEnq)) {
            boolean foundSub = false;
            for (int kk = 0; kk < subOptsEnq.size(); kk++) {
                if (subOptsEnq.get(kk).equalsIgnoreCase(initSubEnq)) {
                    foundSub = true; break;
                }
            }
            if (!foundSub) subOptsEnq.add(1, initSubEnq);
        }
        final Spinner spSubStatus = styledSpinner(act, p, subOptsEnq, initSubEnq);
        addField(act, form, "Current Status", spSubStatus);
        addField(act, form, "Customer Remarks", etRemark);
        addField(act, form, "Next Follow-up Date", nextBtn);
        form.addView(quickDaysRow(act, p, nextBtn, nextRef));

        final LinearLayout ynContainer = new LinearLayout(act);
        ynContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ynLp = UiKit.fullWidthLp(act, 6);
        ynLp.topMargin = UiKit.dp(act, 12);
        form.addView(ynContainer, ynLp);
        bindYnRows(act, p, ynContainer, tdRef);
        final String initActEnq = (isEdit && existing.currentActivity != null
                && !existing.currentActivity.trim().isEmpty())
                ? existing.currentActivity.trim() : "Select Activity";
        final List<String> actOptsEnq = buildOptionList(ACTIVITY_LIST, "Select Activity", initActEnq);
        final Spinner spActivity = styledSpinner(act, p, actOptsEnq, initActEnq);
        addField(act, form, "Current Activity", spActivity);

        final TextView favToggle = new TextView(act);
        favToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        favToggle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        favToggle.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 10), UiKit.dp(act, 14), UiKit.dp(act, 10));
        final Runnable styleFav = new Runnable() {
            @Override
            public void run() {
                favToggle.setText(favRef[0] ? "\u2764\uFE0F Favorite (Yes)" : "\uD83E\uDD0D Mark as Favorite");
                favToggle.setTextColor(favRef[0] ? Color.parseColor("#FB7185") : p.subtext);
                int bg = favRef[0] ? Color.argb(44, 244, 63, 94) : p.inputBg;
                int bd = favRef[0] ? Color.parseColor("#F43F5E") : p.border;
                favToggle.setBackground(UiKit.roundedRect(bg, bd, UiKit.dp(act, 1), UiKit.dp(act, 12)));
            }
        };
        styleFav.run();
        favToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                favRef[0] = !favRef[0];
                styleFav.run();
            }
        });
        LinearLayout.LayoutParams favLp = UiKit.fullWidthLp(act, 6);
        favLp.topMargin = UiKit.dp(act, 10);
        form.addView(favToggle, favLp);

        final boolean[] exRef = {isEdit && existing.hasExchange};
        final EditText[] exF = new EditText[5];
        final String[] exOwnRef = {isEdit ? existing.exchangeOwnership : ""};
        ExchangeHelper.attachForm(act, p, form, exRef, exF, exOwnRef,
                isEdit ? existing.exchangeModel : "",
                isEdit ? existing.exchangeYear : "",
                isEdit ? existing.exchangeKm : "",
                isEdit ? existing.exchangeValue : "",
                isEdit ? existing.exchangeOwnership : "",
                isEdit ? existing.exchangeRemark : "");

        addField(act, form, "City", etCity);

        addFieldHeaderWithAction(act, p, form, "Source", "Add / Edit", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CatalogViews.showManageOptionsDialog(act, catalog, CatalogStore.KIND_SOURCE,
                        "Manage Sources", bindSources);
            }
        });
        form.addView(spSource, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addFieldHeaderWithAction(act, p, form, "Purchase Type", "Add / Edit", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CatalogViews.showManageOptionsDialog(act, catalog, CatalogStore.KIND_FINANCE,
                        "Manage Purchase Types", bindFinance);
            }
        });
        form.addView(spFinance, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addField(act, form, "Budget", etBudget);

        final AlertDialog dlg = new AlertDialog.Builder(act, dialogTheme(p))
                .setTitle(isEdit ? "Edit " + existing.code : "New Enquiry")
                .setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();

        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                UiKit.enableDialogKeyboardScroll(dlg, sv);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String nm = etName.getText().toString().trim();
                        String ph = etPhone.getText().toString().trim();
                        String md;
                        if (spVehicle.getVisibility() == View.VISIBLE
                                && spVehicle.getSelectedItem() != null
                                && !CUSTOM_VEHICLE_OPT.equals(spVehicle.getSelectedItem().toString())) {
                            md = spVehicle.getSelectedItem().toString().trim();
                        } else {
                            md = etModelCustom.getText().toString().trim();
                        }
                        if (nm.isEmpty() || ph.isEmpty() || md.isEmpty()) {
                            toast(act, "Enter Name, Phone & Car Model");
                            return;
                        }
                        Enquiry e = isEdit ? existing : new Enquiry();
                        e.name = nm;
                        e.phone = ph;
                        e.model = md;
                        e.status = STATUS_LIST[spStatus.getSelectedItemPosition()];
                        e.subStatus = selSubStatus(spSubStatus, subOptsEnq);
                        e.currentActivity = selActivity(spActivity, actOptsEnq);
                        e.followUpDate = fuRef[0];
                        e.nextFollowUpDate = nextRef[0];
                        e.remark = etRemark.getText().toString().trim();
                        e.city = etCity.getText().toString().trim();
                        e.source = spSource.getSelectedItem() != null ? spSource.getSelectedItem().toString() : "";
                        e.finance = spFinance.getSelectedItem() != null ? spFinance.getSelectedItem().toString() : "";
                        e.budget = etBudget.getText().toString().trim();
                        e.testDrive = tdRef[0];
                        e.favorite = favRef[0];
                        e.hasExchange = exRef[0];
                        e.exchangeModel = exRef[0] ? exF[0].getText().toString().trim() : "";
                        e.exchangeYear = exRef[0] ? exF[1].getText().toString().trim() : "";
                        e.exchangeKm = exRef[0] ? exF[2].getText().toString().trim() : "";
                        e.exchangeValue = exRef[0] ? exF[3].getText().toString().trim() : "";
                        e.exchangeOwnership = exRef[0] ? exOwnRef[0] : "";
                        e.exchangeRemark = exRef[0] ? exF[4].getText().toString().trim() : "";

                        final View saveBtn = v;
                        final Enquiry ef = e;
                        final String nmF = nm;
                        final String phF = ph;
                        final UserDb dbTmp = new UserDb(act);
                        final boolean viewerIsSuper =
                                TeamAdminSync.isSuperAdmin(act, dbTmp);
                        final String myKey = dbTmp.getOwnerKey();
                        final String existingUid = isEdit
                                ? readEnqSyncUid(dbTmp, ef.id) : "";
                        final String preCode = isEdit
                                ? ef.code : peekNextEnqCode(dbTmp);
                        dbTmp.close();

                        if (isEdit) {
                            boolean keyChanged =
                                    !normName(origName).equals(normName(nmF))
                                    || !normPhone(origPhone).equals(normPhone(phF));
                            if (!keyChanged) {
                                store.update(ef);
                                toast(act, "Enquiry updated");
                                dlg.dismiss();
                                if (onSaved != null) onSaved.run();
                                return;
                            }
                            saveBtn.setEnabled(false);
                            toast(act, "Checking duplicate...");
                            TeamAdminSync.checkDuplicateEnquiryAsync(
                                    viewerIsSuper, nmF, phF, existingUid,
                                    new TeamAdminSync.DupCallback() {
                                @Override public void onResult(
                                        TeamAdminSync.DupCheckResult res) {
                                    if (isActDead(act)) return;
                                    saveBtn.setEnabled(true);
                                    if (!res.networkOk) {
                                        ef.name = origName;
                                        ef.phone = origPhone;
                                        showBlockDialog(act, p,
                                                "Internet Required",
                                                "Please connect to the internet "
                                                + "to check duplicates before "
                                                + "updating Name or Phone.");
                                        return;
                                    }
                                    if (res.exists) {
                                        ef.name = origName;
                                        ef.phone = origPhone;
                                        String body = res.message
                                                + (res.code.isEmpty() ? ""
                                                : "\n\nEnquiry: " + res.code)
                                                + (res.model.isEmpty() ? ""
                                                : "\nModel: " + res.model);
                                        showBlockDialog(act, p,
                                                "Duplicate Enquiry", body);
                                        return;
                                    }
                                    store.update(ef);
                                    toast(act, "Enquiry updated");
                                    dlg.dismiss();
                                    if (onSaved != null) onSaved.run();
                                }
                            });
                        } else {
                            if (myKey == null || myKey.isEmpty()
                                    || "|".equals(myKey)) {
                                toast(act, "Please login again");
                                return;
                            }
                            final String newUid =
                                    java.util.UUID.randomUUID().toString();
                            final String initLogUid =
                                    java.util.UUID.randomUUID().toString();
                            final long nowTs = System.currentTimeMillis();
                            final String today = EnquiryStore.todayIso();
                            ef.code = preCode;
                            if (ef.createdAt == null
                                    || ef.createdAt.trim().isEmpty()) {
                                ef.createdAt = today;
                            }
                            org.json.JSONObject row = new org.json.JSONObject();
                            try {
                                row.put("sync_uid", newUid);
                                row.put("owner_key", myKey);
                                row.put("code", ef.code);
                                row.put("name", ef.name);
                                row.put("phone", ef.phone);
                                row.put("model", ef.model);
                                row.put("city", ef.city == null ? "" : ef.city);
                                row.put("source", ef.source == null
                                        ? "Walk-in" : ef.source);
                                row.put("finance", ef.finance == null
                                        ? "Finance" : ef.finance);
                                row.put("budget", ef.budget == null
                                        ? "" : ef.budget);
                                row.put("follow_up_date", ef.followUpDate == null
                                        ? "" : ef.followUpDate);
                                row.put("next_follow_up_date",
                                        ef.nextFollowUpDate == null
                                        ? "" : ef.nextFollowUpDate);
                                row.put("status", ef.status == null
                                        ? "Warm" : ef.status);
                                row.put("sub_status", ef.subStatus == null ? "" : ef.subStatus);
                                row.put("current_activity", ef.currentActivity == null ? "" : ef.currentActivity);
                                row.put("prev_models", "");
                                row.put("remark", ef.remark == null
                                        ? "" : ef.remark);
                                row.put("test_drive", ef.testDrive ? 1 : 0);
                                row.put("home_meet", ef.homeMeet ? 1 : 0);
                                row.put("is_favorite", ef.favorite ? 1 : 0);
                                row.put("has_exchange", ef.hasExchange ? 1 : 0);
                                row.put("exchange_model",
                                        ef.exchangeModel == null
                                        ? "" : ef.exchangeModel);
                                row.put("exchange_year",
                                        ef.exchangeYear == null
                                        ? "" : ef.exchangeYear);
                                row.put("exchange_km",
                                        ef.exchangeKm == null
                                        ? "" : ef.exchangeKm);
                                row.put("exchange_value",
                                        ef.exchangeValue == null
                                        ? "" : ef.exchangeValue);
                                row.put("exchange_ownership",
                                        ef.exchangeOwnership == null
                                        ? "" : ef.exchangeOwnership);
                                row.put("exchange_remark",
                                        ef.exchangeRemark == null
                                        ? "" : ef.exchangeRemark);
                                row.put("allotted_by_key", "");
                                row.put("allotted_by_name", "");
                                row.put("allotted_at", "");
                                row.put("prev_owner_name", "");
                                row.put("created_at", ef.createdAt);
                                row.put("updated_at", nowTs);
                                row.put("init_log_uid", initLogUid);
                            } catch (Exception ex) {
                                toast(act, "Error preparing enquiry");
                                return;
                            }
                            saveBtn.setEnabled(false);
                            toast(act, "Checking duplicate...");
                            TeamAdminSync.createEnquiryCheckedAsync(
                                    viewerIsSuper, row,
                                    new TeamAdminSync.DupCallback() {
                                @Override public void onResult(
                                        TeamAdminSync.DupCheckResult res) {
                                    if (isActDead(act)) return;
                                    saveBtn.setEnabled(true);
                                    if (!res.networkOk) {
                                        showBlockDialog(act, p,
                                                "Internet Required",
                                                "Please connect to the internet "
                                                + "to check for duplicates "
                                                + "before saving.");
                                        return;
                                    }
                                    if (res.exists) {
                                        String body = res.message
                                                + (res.code.isEmpty() ? ""
                                                : "\n\nEnquiry: " + res.code)
                                                + (res.model.isEmpty() ? ""
                                                : "\nModel: " + res.model);
                                        showBlockDialog(act, p,
                                                "Duplicate Enquiry", body);
                                        return;
                                    }
                                    if (!res.error.isEmpty()) {
                                        toast(act, "Failed: " + res.error);
                                        return;
                                    }
                                    long newId = store.insert(ef);
                                    if (ef.id <= 0 && newId > 0) ef.id = newId;
                                    syncLocalNewIds(act, ef, newUid,
                                            initLogUid, nowTs);
                                    catalog.syncCustomerFromEnquiry(
                                            ef.name, ef.phone, ef.city);
                                    toast(act, "Enquiry saved ("
                                            + ef.code + ")");
                                    dlg.dismiss();
                                    if (onSaved != null) onSaved.run();
                                }
                            });
                        }
                    }
                });
            }
        });
        dlg.show();
    }

    public static void showQuickLogDialog(
            final Activity act, final EnquiryStore store,
            final Enquiry e, final Runnable onSaved) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        final ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12),
                UiKit.dp(act, 18), UiKit.dp(act, 28));
        sv.addView(form);

        TextView head = new TextView(act);
        head.setText(e.code + " \u2022 " + e.name + " (" + e.model + ")");
        head.setTextColor(p.accent);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        form.addView(head, UiKit.fullWidthLp(act, 6));

        final String[] fuRef = {EnquiryStore.todayIso()};
        final String[] nextRef = {
                EnquiryStore.addDaysIso(EnquiryStore.todayIso(), 3)};
        final boolean[] tdRef = {e.testDrive};
        final boolean[] changedRef = {false};

        final TextView fuBtn = dateButton(
                act, p, EnquiryStore.formatDate(fuRef[0]));
        fuBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(act, p, fuRef[0], fuBtn, fuRef);
            }
        });

        final Spinner spStatus = styledSpinner(
                act, p, Arrays.asList(STATUS_LIST), e.status);

        final TextView nextBtn = dateButton(
                act, p, EnquiryStore.formatDate(nextRef[0]));
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pickDate(act, p, nextRef[0], nextBtn, nextRef);
            }
        });

        addField(act, form, "Follow-up Date", fuBtn);
        addField(act, form, "Current Stage", spStatus);
        final String initSub = (e.subStatus == null || e.subStatus.trim().isEmpty())
                ? "Select Status" : e.subStatus.trim();
        final List<String> subOpts = new java.util.ArrayList<String>(
                Arrays.asList(SUB_STATUS_LIST));
        if (!"Select Status".equals(initSub)) {
            boolean found = false;
            for (int kk = 0; kk < subOpts.size(); kk++) {
                if (subOpts.get(kk).equalsIgnoreCase(initSub)) { found = true; break; }
            }
            if (!found) subOpts.add(1, initSub);
        }
        final Spinner spSubStatus = styledSpinner(act, p, subOpts, initSub);
        addField(act, form, "Current Status", spSubStatus);

        final LinearLayout ynContainer = new LinearLayout(act);
        ynContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ynLp = UiKit.fullWidthLp(act, 6);
        ynLp.topMargin = UiKit.dp(act, 12);
        form.addView(ynContainer, ynLp);
        bindYnRows(act, p, ynContainer, tdRef);
        final String initActLog = (e.currentActivity == null || e.currentActivity.trim().isEmpty())
                ? "Select Activity" : e.currentActivity.trim();
        final List<String> actOptsLog = buildOptionList(ACTIVITY_LIST, "Select Activity", initActLog);
        final Spinner spActivityLog = styledSpinner(act, p, actOptsLog, initActLog);
        addField(act, form, "Current Activity", spActivityLog);

        LinearLayout remBox = new LinearLayout(act);
        remBox.setOrientation(LinearLayout.VERTICAL);
        remBox.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 10),
                UiKit.dp(act, 12), UiKit.dp(act, 10));
        remBox.setBackground(UiKit.roundedRect(
                p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));

        final TextView tvCurMeta = new TextView(act);
        tvCurMeta.setTextColor(p.accent);
        tvCurMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tvCurMeta.setTypeface(Typeface.create(
                "sans-serif-medium", Typeface.BOLD));
        remBox.addView(tvCurMeta);

        final TextView tvCurRem = new TextView(act);
        tvCurRem.setTextColor(p.text);
        tvCurRem.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LinearLayout.LayoutParams crLp = UiKit.fullWidthLp(act, 0);
        crLp.topMargin = UiKit.dp(act, 4);
        remBox.addView(tvCurRem, crLp);

        addField(act, form, "Customer Remarks", remBox);

        TextView btnAddRem = new TextView(act);
        btnAddRem.setText("+ Add New Remark");
        btnAddRem.setTextColor(EnquiryViews.onAccentColor(p.accent));
        btnAddRem.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        btnAddRem.setTypeface(Typeface.create(
                "sans-serif-medium", Typeface.BOLD));
        btnAddRem.setGravity(Gravity.CENTER);
        btnAddRem.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 10),
                UiKit.dp(act, 14), UiKit.dp(act, 10));
        btnAddRem.setBackground(UiKit.roundedRect(
                p.accent, 0, 0, UiKit.dp(act, 10)));
        LinearLayout.LayoutParams arLp = UiKit.fullWidthLp(act, 4);
        arLp.topMargin = UiKit.dp(act, 8);
        form.addView(btnAddRem, arLp);

        addField(act, form, "Next Follow-up Date", nextBtn);
        form.addView(quickDaysRow(act, p, nextBtn, nextRef));

        final LinearLayout histBox = new LinearLayout(act);
        histBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hbLp = UiKit.fullWidthLp(act, 4);
        hbLp.topMargin = UiKit.dp(act, 14);
        form.addView(histBox, hbLp);

        fillLogPreview(act, p, store, e, tvCurMeta, tvCurRem, histBox);

        btnAddRem.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String stNow = STATUS_LIST[spStatus.getSelectedItemPosition()];
                String subNow = selSubStatus(spSubStatus, subOpts);
                String actNow = selActivity(spActivityLog, actOptsLog);
                showAddRemarkPopup(act, p, store, e, fuRef[0], stNow, subNow, actNow,
                        new Runnable() {
                    @Override public void run() {
                        changedRef[0] = true;
                        fillLogPreview(act, p, store, e,
                                tvCurMeta, tvCurRem, histBox);
                    }
                });
            }
        });

        final AlertDialog dlg = new AlertDialog.Builder(act, dialogTheme(p))
                .setTitle("Log Follow-Up")
                .setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Update", null)
                .create();

        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface dialog) {
                if (changedRef[0] && onSaved != null) onSaved.run();
            }
        });

        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface dialog) {
                UiKit.enableDialogKeyboardScroll(dlg, sv);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String stF = STATUS_LIST[spStatus.getSelectedItemPosition()];
                        String subF = selSubStatus(spSubStatus, subOpts);
                        String actF = selActivity(spActivityLog, actOptsLog);
                        store.updateFollowUpDetails(
                                e.id, fuRef[0], stF, subF, actF,
                                nextRef[0], tdRef[0], e.homeMeet);
                        e.followUpDate = fuRef[0];
                        e.status = stF; e.subStatus = subF; e.currentActivity = actF;
                        e.nextFollowUpDate = nextRef[0];
                        e.testDrive = tdRef[0];
                        changedRef[0] = true;
                        toast(act, "Follow-up updated");
                        dlg.dismiss();
                    }
                });
            }
        });
        dlg.show();
    }

    private static void showAddRemarkPopup(
            final Activity act, final ThemeEngine.Palette p,
            final EnquiryStore store, final Enquiry e,
            final String logDate, final String status, final String subStatus,
            final String currentActivity, final Runnable onAdded) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 10),
                UiKit.dp(act, 18), UiKit.dp(act, 8));

        TextView note = new TextView(act);
        note.setText(e.code + " \u2022 " + e.name
                + " (Date & time added automatically)");
        note.setTextColor(p.subtext);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        box.addView(note, UiKit.fullWidthLp(act, 8));

        final EditText etNew = UiKit.input(act, "Write new remark *",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etNew.setSingleLine(false);
        etNew.setMinLines(3);
        etNew.setGravity(Gravity.TOP | Gravity.START);
        box.addView(etNew, UiKit.fullWidthLp(act, 4));

        final AlertDialog pop = new AlertDialog.Builder(act, dialogTheme(p))
                .setTitle("Add New Remark")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add Remark", null)
                .create();

        pop.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface dialog) {
                pop.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setTextColor(p.accent);
                pop.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String rm = etNew.getText().toString().trim();
                        if (rm.isEmpty()) {
                            toast(act, "Please write a remark");
                            return;
                        }
                        store.addRemarkOnly(e.id, logDate, status, subStatus, currentActivity, rm);
                        e.subStatus = subStatus;
                        e.currentActivity = currentActivity;
                        e.remark = rm;
                        e.followUpDate = logDate;
                        e.status = status;
                        toast(act, "Remark added");
                        pop.dismiss();
                        if (onAdded != null) onAdded.run();
                    }
                });
            }
        });
        pop.show();
    }

    public static String fmtStage(String st, String sub) {
        String a = st == null ? "" : st.trim();
        String b = sub == null ? "" : sub.trim();
        return b.isEmpty() ? a : a + " \u2022 " + b;
    }

    public static String fmtStageAct(String st, String sub, String act) {
        String base = fmtStage(st, sub);
        String c = act == null ? "" : act.trim();
        if (c.isEmpty()) return base;
        return base.isEmpty() ? c : base + " \u2022 " + c;
    }

    private static void fillLogPreview(
            Activity act, ThemeEngine.Palette p, EnquiryStore store,
            Enquiry e, TextView tvCurMeta, TextView tvCurRem,
            LinearLayout histBox) {
        List<Enquiry.FollowUpLog> logs = store.getLogs(e.id);
        if (!logs.isEmpty()) {
            Enquiry.FollowUpLog top = logs.get(0);
            tvCurMeta.setVisibility(View.VISIBLE);
            tvCurMeta.setText(EnquiryStore.formatDateTime(
                    top.logDate, top.updatedAt) + " \u2022 " + fmtStageAct(top.status, top.subStatus, top.currentActivity));
            tvCurRem.setText(top.remark);
        } else if (e.remark != null && !e.remark.trim().isEmpty()) {
            tvCurMeta.setVisibility(View.VISIBLE);
            tvCurMeta.setText(EnquiryStore.formatDate(e.followUpDate)
                    + " \u2022 " + fmtStageAct(e.status, e.subStatus, e.currentActivity));
            tvCurRem.setText(e.remark.trim());
        } else {
            tvCurMeta.setVisibility(View.GONE);
            tvCurRem.setText("No remark added yet.");
        }

        histBox.removeAllViews();
        if (logs.isEmpty()) return;
        histBox.addView(UiKit.label(act,
                "Recent History (" + logs.size() + ")"),
                UiKit.fullWidthLp(act, 6));
        int max = Math.min(logs.size(), 5);
        for (int k = 0; k < max; k++) {
            Enquiry.FollowUpLog l = logs.get(k);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 8),
                    UiKit.dp(act, 10), UiKit.dp(act, 8));
            row.setBackground(UiKit.roundedRect(p.inputBg, p.border,
                    UiKit.dp(act, 1), UiKit.dp(act, 10)));

            TextView meta = new TextView(act);
            meta.setText(EnquiryStore.formatDateTime(l.logDate, l.updatedAt)
                    + " \u2022 " + fmtStageAct(l.status, l.subStatus, l.currentActivity));
            meta.setTextColor(p.accent);
            meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            meta.setTypeface(Typeface.create(
                    "sans-serif-medium", Typeface.BOLD));
            row.addView(meta);

            TextView rem = new TextView(act);
            rem.setText(l.remark);
            rem.setTextColor(p.text);
            rem.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            row.addView(rem);
            histBox.addView(row, UiKit.fullWidthLp(act, 6));
        }
    }

    private static void bindYnRows(final Activity act, final ThemeEngine.Palette p,
                                   final LinearLayout container,
                                   final boolean[] tdRef) {
        container.removeAllViews();
        container.addView(buildYnRow(act, p, "Test Drive", tdRef[0], new BoolCallback() {
            @Override
            public void onChanged(boolean value) {
                if (tdRef[0] != value) {
                    tdRef[0] = value;
                    container.post(new Runnable() {
                        @Override
                        public void run() {
                            bindYnRows(act, p, container, tdRef);
                        }
                    });
                }
            }
        }), UiKit.fullWidthLp(act, 0));
    }

    public static LinearLayout buildYnRow(Activity act, ThemeEngine.Palette p, String label,
                                          boolean value, final BoolCallback cb) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 7), UiKit.dp(act, 8), UiKit.dp(act, 7));
        row.setBackground(UiKit.roundedRect(p.inputBg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 12)));

        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextColor(p.text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout sw = new LinearLayout(act);
        sw.setOrientation(LinearLayout.HORIZONTAL);
        int pad = UiKit.dp(act, 2);
        sw.setPadding(pad, pad, pad, pad);
        sw.setBackground(UiKit.roundedRect(p.bg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 999)));

        int okFill = Color.argb(p.isLight ? 40 : 52, Color.red(p.ok), Color.green(p.ok), Color.blue(p.ok));
        int errFill = Color.argb(p.isLight ? 36 : 52, Color.red(p.err), Color.green(p.err), Color.blue(p.err));

        TextView btnYes = new TextView(act);
        btnYes.setText("Yes");
        btnYes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        btnYes.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnYes.setTextColor(value ? p.ok : p.subtext);
        btnYes.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 4), UiKit.dp(act, 10), UiKit.dp(act, 4));
        if (value) {
            btnYes.setBackground(UiKit.roundedRect(okFill, 0, 0, UiKit.dp(act, 999)));
        }
        btnYes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onChanged(true);
            }
        });

        TextView btnNo = new TextView(act);
        btnNo.setText("No");
        btnNo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        btnNo.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnNo.setTextColor(!value ? p.err : p.subtext);
        btnNo.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 4), UiKit.dp(act, 10), UiKit.dp(act, 4));
        if (!value) {
            btnNo.setBackground(UiKit.roundedRect(errFill, 0, 0, UiKit.dp(act, 999)));
        }
        btnNo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cb.onChanged(false);
            }
        });

        sw.addView(btnYes);
        sw.addView(btnNo);
        row.addView(sw);
        return row;
    }

    private static LinearLayout quickDaysRow(final Activity act, ThemeEngine.Palette p,
                                             final TextView targetBtn, final String[] dateRef) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.topMargin = UiKit.dp(act, 7);
        row.setLayoutParams(rLp);

        int[] days = {1, 2, 3, 7};
        for (final int d : days) {
            TextView chip = new TextView(act);
            chip.setText("+" + d + "d");
            chip.setTextColor(p.accent);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            chip.setPadding(UiKit.dp(act, 11), UiKit.dp(act, 5), UiKit.dp(act, 11), UiKit.dp(act, 5));
            chip.setBackground(UiKit.roundedRect(p.inputBg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 999)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(act, 7);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dateRef[0] = EnquiryStore.addDaysIso(EnquiryStore.todayIso(), d);
                    targetBtn.setText(EnquiryStore.formatDate(dateRef[0]));
                }
            });
            row.addView(chip, lp);
        }
        return row;
    }

    private static TextView dateButton(Activity act, ThemeEngine.Palette p, String text) {
        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextColor(p.text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tv.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12), UiKit.dp(act, 14), UiKit.dp(act, 12));
        tv.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        return tv;
    }

    private static void pickDate(Activity act, ThemeEngine.Palette p, String iso,
                                 final TextView btn, final String[] ref) {
        Calendar c = EnquiryStore.parseIso(iso);
        new DatePickerDialog(act, dialogTheme(p), new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                ref[0] = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                btn.setText(EnquiryStore.formatDate(ref[0]));
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private static Spinner styledSpinner(Activity act, final ThemeEngine.Palette p, List<String> items, String sel) {
        Spinner sp = new Spinner(act);
        sp.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        bindSpinnerAdapter(act, p, sp, items);
        int idx = indexOfIgnoreCase(items, sel);
        if (idx >= 0) sp.setSelection(idx);
        return sp;
    }

    private static void bindSpinnerAdapter(Activity act, final ThemeEngine.Palette p, Spinner sp, List<String> items) {
        ArrayAdapter<String> ad = new ArrayAdapter<String>(act, android.R.layout.simple_spinner_item,
                new ArrayList<String>(items)) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(p.text);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                tv.setPadding(UiKit.dp(getContext(), 12), UiKit.dp(getContext(), 11),
                        UiKit.dp(getContext(), 12), UiKit.dp(getContext(), 11));
                return tv;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(position, convertView, parent);
                tv.setTextColor(p.text);
                tv.setBackgroundColor(p.card);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
                tv.setPadding(UiKit.dp(getContext(), 14), UiKit.dp(getContext(), 12),
                        UiKit.dp(getContext(), 14), UiKit.dp(getContext(), 12));
                return tv;
            }
        };
        sp.setAdapter(ad);
    }

    private static int indexOfIgnoreCase(List<String> list, String target) {
        if (target == null || target.trim().isEmpty()) return -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equalsIgnoreCase(target.trim())) return i;
        }
        return -1;
    }

    private static void addFieldHeaderWithAction(Activity act, ThemeEngine.Palette p, LinearLayout parent,
                                                 String label, String actionLabel, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.topMargin = UiKit.dp(act, 10);
        rLp.bottomMargin = UiKit.dp(act, 4);

        TextView lbl = new TextView(act);
        lbl.setText(label);
        lbl.setTextColor(p.subtext);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btn = new TextView(act);
        btn.setText(actionLabel);
        btn.setTextColor(p.accent);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btn.setPadding(UiKit.dp(act, 9), UiKit.dp(act, 3), UiKit.dp(act, 9), UiKit.dp(act, 3));
        btn.setBackground(UiKit.roundedRect(p.inputBg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 999)));
        btn.setOnClickListener(click);
        row.addView(btn);

        parent.addView(row, rLp);
    }

    private static void addField(Activity act, LinearLayout parent, String label, View field) {
        TextView lbl = UiKit.label(act, label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(act, 10);
        lp.bottomMargin = UiKit.dp(act, 4);
        parent.addView(lbl, lp);
        parent.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static void toast(Activity act, String msg) {
        Toast.makeText(act, msg, Toast.LENGTH_SHORT).show();
    }

    private static String normName(String s) {
        return s == null ? ""
                : s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.US);
    }

    private static String normPhone(String s) {
        String d = s == null ? "" : s.replaceAll("[^0-9]", "");
        while (d.length() > 9 && d.startsWith("0")) d = d.substring(1);
        if (d.length() == 13 && d.startsWith("910")) d = d.substring(3);
        else if (d.length() == 12 && d.startsWith("91")) d = d.substring(2);
        return d;
    }

    private static boolean isActDead(Activity act) {
        if (act == null || act.isFinishing()) return true;
        return android.os.Build.VERSION.SDK_INT >= 17 && act.isDestroyed();
    }

    private static void showBlockDialog(
            final Activity act, final ThemeEngine.Palette p,
            String title, String msg) {
        if (isActDead(act)) return;
        new AlertDialog.Builder(act, dialogTheme(p))
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    private static String readEnqSyncUid(UserDb db, long id) {
        android.database.Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT sync_uid FROM enquiries WHERE id = ? LIMIT 1",
                new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() && c.getString(0) != null
                    ? c.getString(0).trim() : "";
        } catch (Exception e) { return ""; }
        finally { c.close(); }
    }

    private static String peekNextEnqCode(UserDb db) {
        int seq = 101;
        android.database.sqlite.SQLiteDatabase sql =
                db.getReadableDatabase();
        android.database.Cursor c = sql.rawQuery(
                "SELECT v FROM meta WHERE k = 'enq_seq' LIMIT 1", null);
        try {
            if (c.moveToFirst()) seq = Integer.parseInt(c.getString(0));
        } catch (Exception ignored) {}
        finally { c.close(); }
        while (true) {
            String cand = "ENQ-" + seq;
            android.database.Cursor c2 = sql.rawQuery(
                    "SELECT id FROM enquiries WHERE code = ? LIMIT 1",
                    new String[]{cand});
            boolean used;
            try { used = c2.moveToFirst(); } finally { c2.close(); }
            if (!used) return cand;
            seq++;
        }
    }

    private static void syncLocalNewIds(
            Activity act, Enquiry ef, String newUid,
            String initLogUid, long nowTs) {
        UserDb dbUp = new UserDb(act);
        try {
            android.database.sqlite.SQLiteDatabase sql =
                    dbUp.getWritableDatabase();
            android.content.ContentValues ucv =
                    new android.content.ContentValues();
            ucv.put("sync_uid", newUid);
            ucv.put("updated_at", nowTs + 1L);
            ucv.put("deleted", 0);
            sql.update("enquiries", ucv, "id = ?",
                    new String[]{String.valueOf(ef.id)});
            if (ef.remark != null && !ef.remark.trim().isEmpty()) {
                android.content.ContentValues lcv =
                        new android.content.ContentValues();
                lcv.put("sync_uid", initLogUid);
                lcv.put("enquiry_uid", newUid);
                lcv.put("updated_at", nowTs);
                lcv.put("deleted", 0);
                sql.update("follow_up_logs", lcv, "enquiry_id = ?",
                        new String[]{String.valueOf(ef.id)});
            }
            if (ef.code != null && ef.code.startsWith("ENQ-")) {
                try {
                    int n = Integer.parseInt(ef.code.substring(4));
                    int cur = 101;
                    android.database.Cursor mc = sql.rawQuery(
                            "SELECT v FROM meta WHERE k = 'enq_seq' LIMIT 1",
                            null);
                    try {
                        if (mc.moveToFirst())
                            cur = Integer.parseInt(mc.getString(0));
                    } catch (Exception ignored) {}
                    finally { mc.close(); }
                    if (n + 1 > cur) {
                        android.content.ContentValues mv =
                                new android.content.ContentValues();
                        mv.put("k", "enq_seq");
                        mv.put("v", String.valueOf(n + 1));
                        sql.insertWithOnConflict("meta", null, mv,
                                android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE);
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        finally { dbUp.close(); }
    }
}
