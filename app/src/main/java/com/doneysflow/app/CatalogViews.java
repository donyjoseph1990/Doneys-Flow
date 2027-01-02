package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class CatalogViews {
    private static boolean custSearchOpen = false;
    private static String custSearchQuery = "";
    private static boolean vehSearchOpen = false;
    private static String vehSearchMode = "All";
    private static String vehSearchQuery = "";

    public static final String[] CUST_FILTERS = {"All", "\u2764\uFE0F Favorite", "With Enquiries", "No Enquiries"};
    public static final String[] VEH_FILTERS = {"All", "In Stock", "TD Ready", "Petrol", "Diesel", "EV / Hybrid", "CNG"};
    public static final String[] FUEL_LIST = {"Petrol", "Diesel", "CNG", "EV", "Hybrid"};
    public static final String[] STOCK_LIST = {"In Stock", "Booking Open", "Waitlist", "Out of Stock"};

    private static final String OPT_CUSTOM = "Custom / Type manually...";
    private static final String OPT_NONE = "None";

    public interface FilterCb {
        void onFilter(String f);
    }

    public interface VehicleSavedCb {
        void onSaved(String displayLabel);
    }

    // ---- CUSTOMERS TAB ----

    public static LinearLayout buildCustomersTab(final Activity act, final EnquiryStore store,
                                                 final CatalogStore catalog, final String activeFilter,
                                                 final FilterCb fcb, final Runnable onChanged) {
        return buildCustomersTab(act, null, store, catalog, activeFilter, fcb, onChanged);
    }

    public static LinearLayout buildCustomersTab(final Activity act, final UserDb db, final EnquiryStore store,
                                                 final CatalogStore catalog, final String activeFilter,
                                                 final FilterCb fcb, final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 14), UiKit.dp(act, 16), UiKit.dp(act, 24));

        TextView head = new TextView(act);
        head.setText("Customers");
        head.setTextColor(p.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        body.addView(head);

        TextView sub = new TextView(act);
        sub.setText("App-only directory — Call or SMS without cluttering phone contacts");
        sub.setTextColor(p.subtext);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        body.addView(sub, UiKit.fullWidthLp(act, 14));

        LinearLayout actionRow = new LinearLayout(act);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.addView(EnquiryViews.filledChip(act, p, "+ Add Customer", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SharedCustomerHelper.openAdd(act, db, catalog, onChanged);
            }
        }));
        body.addView(actionRow, UiKit.fullWidthLp(act, 12));

        HorizontalScrollView hsv = new HorizontalScrollView(act);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(act);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        for (final String f : CUST_FILTERS) {
            boolean sel = f.equals(activeFilter);
            View.OnClickListener cl = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    fcb.onFilter(f);
                }
            };
            TextView ch = sel ? EnquiryViews.filledChip(act, p, f, cl) : EnquiryViews.outlinedChip(act, p, f, cl);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(act, 7);
            chips.addView(ch, lp);
        }
        hsv.addView(chips);
        body.addView(hsv, UiKit.fullWidthLp(act, 14));

        List<CatalogStore.Customer> all = catalog.getCustomers();
        List<CatalogStore.Customer> shown = new ArrayList<>();
        for (CatalogStore.Customer cu : all) {
            int cnt = catalog.countEnquiriesForPhone(cu.phone);
            if ("\u2764\uFE0F Favorite".equals(activeFilter) && !cu.favorite) continue;
            if ("With Enquiries".equals(activeFilter) && cnt == 0) continue;
            if ("No Enquiries".equals(activeFilter) && cnt > 0) continue;
            shown.add(cu);
        }

        TextView tvCnt = new TextView(act);
        tvCnt.setText("Showing " + shown.size() + " of " + all.size() + " customers");
        tvCnt.setTextColor(p.muted);
        tvCnt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        /* count replaced by search bar */

                final ThemeEngine.Palette csPalette = ThemeEngine.current(act);
        final java.util.List<CatalogStore.Customer> csAll = all;
        final java.util.List<CatalogStore.Customer> csChip = shown;
        final SharedCustomerHelper.NewEnqCb csShCb = new SharedCustomerHelper.NewEnqCb() {
            @Override public void onNewEnquiry(SharedCustomerHelper.SharedCust sc) {
                CatalogStore.Customer tmp = new CatalogStore.Customer();
                tmp.name = sc.name; tmp.phone = sc.phone; tmp.city = sc.city; tmp.notes = sc.notes;
                EnquiryDialogs.showEnquiryDialog(act, store, catalog, null, tmp.name, tmp.phone, tmp.city, onChanged);
            }
        };
        LinearLayout csCntRow = new LinearLayout(act);
        csCntRow.setOrientation(LinearLayout.HORIZONTAL); csCntRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextView csCountTv = new TextView(act);
        csCountTv.setTextColor(csPalette.muted); csCountTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        csCntRow.addView(csCountTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView csSearchBtn = new TextView(act);
        csSearchBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        csSearchBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        csSearchBtn.setPadding(UiKit.dp(act, 13), UiKit.dp(act, 6), UiKit.dp(act, 13), UiKit.dp(act, 6));
        styleCustSearchBtn(act, csPalette, csSearchBtn, custSearchOpen);
        csCntRow.addView(csSearchBtn, new LinearLayout.LayoutParams(-2, -2));
        body.addView(csCntRow, UiKit.fullWidthLp(act, 10));
        final LinearLayout csPanel = new LinearLayout(act);
        csPanel.setOrientation(LinearLayout.HORIZONTAL); csPanel.setGravity(Gravity.CENTER_VERTICAL);
        csPanel.setVisibility(custSearchOpen ? View.VISIBLE : View.GONE);
        final android.widget.EditText csEt = UiKit.input(act, "Search phone, name or city...",
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        csEt.setSingleLine(true);
        if (!custSearchQuery.isEmpty()) { csEt.setText(custSearchQuery); csEt.setSelection(custSearchQuery.length()); }
        LinearLayout.LayoutParams csEtLp = new LinearLayout.LayoutParams(0, -2, 1f);
        csEtLp.rightMargin = UiKit.dp(act, 6); csPanel.addView(csEt, csEtLp);
        TextView csClearBtn = new TextView(act); csClearBtn.setText("Clear"); csClearBtn.setTextColor(csPalette.subtext);
        csClearBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f); csClearBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        csClearBtn.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 11), UiKit.dp(act, 12), UiKit.dp(act, 11));
        csClearBtn.setBackground(UiKit.roundedRect(csPalette.card, csPalette.border, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        csPanel.addView(csClearBtn, new LinearLayout.LayoutParams(-2, -2));
        body.addView(csPanel, UiKit.fullWidthLp(act, 10));
        final LinearLayout csCardsBox = new LinearLayout(act); csCardsBox.setOrientation(LinearLayout.VERTICAL);
        body.addView(csCardsBox, UiKit.fullWidthLp(act, 0));
        renderCustResults(act, csPalette, db, store, catalog, csAll, csChip, activeFilter, custSearchQuery, csCountTv, csCardsBox, csShCb, onChanged, true);
        csEt.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                custSearchQuery = s == null ? "" : s.toString();
                renderCustResults(act, csPalette, db, store, catalog, csAll, csChip, activeFilter, custSearchQuery, csCountTv, csCardsBox, csShCb, onChanged, false);
            }
        });
        csClearBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { csEt.setText(""); } });
        csSearchBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                custSearchOpen = !custSearchOpen; styleCustSearchBtn(act, csPalette, csSearchBtn, custSearchOpen);
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
                if (custSearchOpen) { csPanel.setVisibility(View.VISIBLE); csEt.requestFocus(); if (imm != null) imm.showSoftInput(csEt, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT); }
                else { if (imm != null && v.getWindowToken() != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0); csPanel.setVisibility(View.GONE); custSearchQuery = ""; csEt.setText(""); }
            }
        });

        return body;
    }

    private static LinearLayout buildCustomerCard(final Activity act, final EnquiryStore store,
                                                  final CatalogStore catalog, final CatalogStore.Customer cu,
                                                  final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        int enqCount = catalog.countEnquiriesForPhone(cu.phone);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 14), UiKit.dp(act, 14), UiKit.dp(act, 14));
        card.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 16)));

        LinearLayout top = new LinearLayout(act);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);

        TextView tvName = new TextView(act);
        tvName.setText(cu.name);
        tvName.setTextColor(p.text);
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvName.setSingleLine(true);
        tvName.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(tvName);

        TextView tvSub = new TextView(act);
        tvSub.setText(cu.phone + (cu.city.isEmpty() ? "" : " • " + cu.city));
        tvSub.setTextColor(p.subtext);
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        info.addView(tvSub);

        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int bBg = Color.argb(p.isLight ? 32 : 48, Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent));
        TextView bCnt = pillBadge(act, enqCount + (enqCount == 1 ? " Enquiry" : " Enquiries"), bBg, p.accent);
        
        TextView favBtn = new TextView(act);
        favBtn.setText(cu.favorite ? "\u2764\uFE0F" : "\uD83E\uDD0D");
        favBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        favBtn.setPadding(UiKit.dp(act, 6), UiKit.dp(act, 2), UiKit.dp(act, 6), UiKit.dp(act, 2));
        favBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !cu.favorite;
                catalog.updateCustomerFavorite(cu.id, next);
                store.setFavoriteByPhone(cu.phone, next);
                if (onChanged != null) onChanged.run();
            }
        });
        top.addView(favBtn);
        top.addView(bCnt);
        card.addView(top, UiKit.fullWidthLp(act, cu.notes.isEmpty() ? 10 : 8));

        if (!cu.notes.isEmpty()) {
            TextView tvNotes = new TextView(act);
            tvNotes.setText(cu.notes);
            tvNotes.setTextColor(p.subtext);
            tvNotes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tvNotes.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 7), UiKit.dp(act, 10), UiKit.dp(act, 7));
            tvNotes.setBackground(UiKit.roundedRect(p.inputBg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 10)));
            card.addView(tvNotes, UiKit.fullWidthLp(act, 10));
        }

        HorizontalScrollView actScroll = new HorizontalScrollView(act);
        actScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout acts = new LinearLayout(act);
        acts.setOrientation(LinearLayout.HORIZONTAL);

        acts.addView(smallBtn(act, "+ Enquiry", p.accent, EnquiryViews.onAccentColor(p.accent), 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.showEnquiryDialog(act, store, catalog, null, cu.name, cu.phone, cu.city, onChanged);
            }
        }), btnGap(act));
        acts.addView(smallBtn(act, "Call", p.inputBg, p.text, p.border, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.dialPhone(act, cu.phone);
            }
        }), btnGap(act));
        acts.addView(smallBtn(act, "WhatsApp", p.inputBg, p.text, p.border, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.openWhatsApp(act, cu.phone, "Hello " + cu.name + ", ");
            }
        }), btnGap(act));
        acts.addView(smallBtn(act, "Edit", p.inputBg, p.text, p.border, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCustomerDialog(act, catalog, cu, onChanged);
            }
        }), btnGap(act));

        int errBg = Color.argb(p.isLight ? 30 : 48, Color.red(p.err), Color.green(p.err), Color.blue(p.err));
        acts.addView(smallBtn(act, "Delete", errBg, p.err, 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDeleteSimple(act, p, "Delete Customer?", "Remove " + cu.name + " from Customers directory?",
                        new Runnable() {
                            @Override
                            public void run() {
                                catalog.deleteCustomer(cu.id);
                                Toast.makeText(act, "Customer deleted", Toast.LENGTH_SHORT).show();
                                if (onChanged != null) onChanged.run();
                            }
                        });
            }
        }));

        actScroll.addView(acts);
        card.addView(actScroll);
        return card;
    }

    public static void showCustomerDialog(final Activity act, final CatalogStore catalog,
                                          final CatalogStore.Customer existing, final Runnable onSaved) {
        final boolean isEdit = existing != null;
        final ThemeEngine.Palette p = ThemeEngine.current(act);

        final boolean[] favRef = {existing != null && existing.favorite};
        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12), UiKit.dp(act, 18), UiKit.dp(act, 24));
        sv.addView(form);

        final EditText etName = UiKit.input(act, "Customer full name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etPhone = UiKit.input(act, "Mobile number", InputType.TYPE_CLASS_PHONE);
        final EditText etCity = UiKit.input(act, "City / Location (optional)", InputType.TYPE_CLASS_TEXT);
        final EditText etNotes = UiKit.input(act, "Notes (optional)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etNotes.setSingleLine(false);
        etNotes.setMinLines(2);
        etNotes.setGravity(Gravity.TOP | Gravity.START);

        if (isEdit) {
            etName.setText(existing.name);
            etPhone.setText(existing.phone);
            etCity.setText(existing.city);
            etNotes.setText(existing.notes);
        }

        addField(act, form, "Customer Name *", etName);
        addField(act, form, "Phone Number *", etPhone);
        addField(act, form, "City", etCity);
        addField(act, form, "Notes", etNotes);

        
        final TextView favToggle = new TextView(act);
        favToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        favToggle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        favToggle.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 10), UiKit.dp(act, 14), UiKit.dp(act, 10));
        final Runnable styleFav = new Runnable() {
            @Override
            public void run() {
                favToggle.setText(favRef[0] ? "\u2764\uFE0F Favorite Customer (Yes)" : "\uD83E\uDD0D Mark as Favorite");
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
        LinearLayout.LayoutParams favLp = UiKit.fullWidthLp(act, 4);
        favLp.topMargin = UiKit.dp(act, 12);
        form.addView(favToggle, favLp);

        final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle(isEdit ? "Edit Customer" : "Add Customer")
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
                        if (nm.isEmpty() || ph.isEmpty()) {
                            Toast.makeText(act, "Enter Name & Phone Number", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        String npCheck = CatalogStore.normPhone(ph);
                        if (npCheck.length() >= 9) {
                            CatalogStore.Customer cDup = catalog.findCustomerByPhone(npCheck, (isEdit && existing != null) ? existing.id : -1L);
                            if (cDup != null) { Toast.makeText(act, "Duplicate phone in My Customers: " + cDup.name, Toast.LENGTH_LONG).show(); return; }
                            UserDb chkDb = new UserDb(act);
                            try {
                                SharedCustomerHelper.SharedCust sDup = SharedCustomerHelper.findByPhone(chkDb, npCheck, "");
                                if (sDup != null) { Toast.makeText(act, "Duplicate phone in Shared Customers: " + sDup.name, Toast.LENGTH_LONG).show(); return; }
                            } finally { chkDb.close(); }
                        }
                        CatalogStore.Customer cu = isEdit ? existing : new CatalogStore.Customer();
                        cu.name = nm;
                        cu.phone = ph;
                        cu.city = etCity.getText().toString().trim();
                        cu.notes = etNotes.getText().toString().trim();
                        cu.favorite = favRef[0];
                        catalog.saveCustomer(cu);
                        new EnquiryStore(new UserDb(act)).setFavoriteByPhone(cu.phone, cu.favorite);
                        Toast.makeText(act, isEdit ? "Customer updated" : "Customer added", Toast.LENGTH_SHORT).show();
                        dlg.dismiss();
                        if (onSaved != null) onSaved.run();
                    }
                });
            }
        });
        dlg.show();
    }

    // ---- VEHICLES TAB ----

    public static LinearLayout buildVehiclesTab(final Activity act, final CatalogStore catalog,
                                                final String activeFilter, final FilterCb fcb,
                                                final Runnable onChanged) {
        return buildVehiclesTab(act, null, null, catalog, activeFilter, fcb, onChanged);
    }

    public static LinearLayout buildVehiclesTab(final Activity act, final UserDb db,
                                                final EnquiryStore store, final CatalogStore catalog,
                                                final String activeFilter, final FilterCb fcb,
                                                final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 14), UiKit.dp(act, 16), UiKit.dp(act, 24));

        TextView head = new TextView(act);
        head.setText("Vehicles Catalog");
        head.setTextColor(p.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        body.addView(head);

        TextView sub = new TextView(act);
        sub.setText("Skoda lineup preloaded — select Brand, Model & Variant from dropdowns");
        sub.setTextColor(p.subtext);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        body.addView(sub, UiKit.fullWidthLp(act, 14));

        LinearLayout actionRow = new LinearLayout(act);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        avLp.rightMargin = UiKit.dp(act, 8);
        actionRow.addView(EnquiryViews.filledChip(act, p, "+ Add Vehicle", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showVehicleDialog(act, catalog, null, new VehicleSavedCb() {
                    @Override
                    public void onSaved(String displayLabel) {
                        long newVid = catalog.findLatestVehicleIdByLabel(displayLabel);
                        if (onChanged != null) onChanged.run();
                        if (newVid > 0) {
                            VehiclePhotoHelper.showPhotoManagerDialog(
                                    act, catalog, newVid, onChanged);
                        }
                    }
                });
            }
        }), avLp);
        final boolean lookupActive = store != null
                && !VehicleLookupHelper.vehTabSelectedLabel.isEmpty();
        if (store != null) {
            View.OnClickListener lkClick = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    java.util.List<VehicleLookupHelper.LookupVehicle> lvList =
                            VehicleLookupHelper.buildLocalVehicleList(catalog, store);
                    VehicleLookupHelper.showPickerDialog(act, p, lvList,
                            new VehicleLookupHelper.PickCb() {
                                @Override public void onPicked(VehicleLookupHelper.LookupVehicle lv) {
                                    VehicleLookupHelper.vehTabSelectedLabel = lv.label;
                                    VehicleLookupHelper.vehTabTeamMode = false;
                                    if (onChanged != null) onChanged.run();
                                }
                            });
                }
            };
            TextView btnLookup = lookupActive
                    ? EnquiryViews.filledChip(act, p, "Vehicle Lookup", lkClick)
                    : EnquiryViews.outlinedChip(act, p, "Vehicle Lookup", lkClick);
            actionRow.addView(btnLookup);
        }
        body.addView(actionRow, UiKit.fullWidthLp(act, 12));

        if (lookupActive) {
            LinearLayout lookupHost = new LinearLayout(act);
            lookupHost.setOrientation(LinearLayout.VERTICAL);
            VehicleLookupHelper.renderVehiclesTabLookup(
                    act, p, db, store, catalog, lookupHost, onChanged);
            body.addView(lookupHost, UiKit.fullWidthLp(act, 0));
            return body;
        }

        HorizontalScrollView hsv = new HorizontalScrollView(act);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(act);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        for (final String f : VEH_FILTERS) {
            boolean sel = f.equals(activeFilter);
            View.OnClickListener cl = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    fcb.onFilter(f);
                }
            };
            TextView ch = sel ? EnquiryViews.filledChip(act, p, f, cl) : EnquiryViews.outlinedChip(act, p, f, cl);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(act, 7);
            chips.addView(ch, lp);
        }
        hsv.addView(chips);
        body.addView(hsv, UiKit.fullWidthLp(act, 14));

        final List<CatalogStore.Vehicle> all = catalog.getVehicles();

        LinearLayout cntRow = new LinearLayout(act);
        cntRow.setOrientation(LinearLayout.HORIZONTAL);
        cntRow.setGravity(Gravity.CENTER_VERTICAL);

        final TextView tvCnt = new TextView(act);
        tvCnt.setTextColor(p.muted);
        tvCnt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        cntRow.addView(tvCnt, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView btnSearch = new TextView(act);
        btnSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        btnSearch.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnSearch.setPadding(UiKit.dp(act, 13), UiKit.dp(act, 6),
                UiKit.dp(act, 13), UiKit.dp(act, 6));
        styleVehSearchBtn(act, p, btnSearch, vehSearchOpen);
        cntRow.addView(btnSearch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(cntRow, UiKit.fullWidthLp(act, 10));

        final LinearLayout searchPanel = new LinearLayout(act);
        searchPanel.setOrientation(LinearLayout.VERTICAL);
        searchPanel.setVisibility(vehSearchOpen ? View.VISIBLE : View.GONE);

        LinearLayout modeRow = new LinearLayout(act);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        final String[] modes = {"All", "Model", "Variant"};
        final TextView[] modeBtns = new TextView[modes.length];
        for (int mi = 0; mi < modes.length; mi++) {
            final String md = modes[mi];
            final TextView mb = new TextView(act);
            mb.setText(md);
            mb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
            mb.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            mb.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 5),
                    UiKit.dp(act, 12), UiKit.dp(act, 5));
            styleVehModeChip(act, p, mb, md.equals(vehSearchMode));
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            mLp.rightMargin = UiKit.dp(act, 6);
            modeBtns[mi] = mb;
            modeRow.addView(mb, mLp);
        }
        searchPanel.addView(modeRow, UiKit.fullWidthLp(act, 8));

        LinearLayout inRow = new LinearLayout(act);
        inRow.setOrientation(LinearLayout.HORIZONTAL);
        inRow.setGravity(Gravity.CENTER_VERTICAL);

        final android.widget.EditText etSearch = UiKit.input(
                act, vehSearchHint(vehSearchMode),
                android.text.InputType.TYPE_CLASS_TEXT);
        etSearch.setSingleLine(true);
        if (!vehSearchQuery.isEmpty()) {
            etSearch.setText(vehSearchQuery);
            etSearch.setSelection(vehSearchQuery.length());
        }
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = UiKit.dp(act, 6);
        inRow.addView(etSearch, etLp);

        TextView btnClear = new TextView(act);
        btnClear.setText("Clear");
        btnClear.setTextColor(p.subtext);
        btnClear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        btnClear.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnClear.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 11),
                UiKit.dp(act, 12), UiKit.dp(act, 11));
        btnClear.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));
        inRow.addView(btnClear, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        searchPanel.addView(inRow, UiKit.fullWidthLp(act, 10));
        body.addView(searchPanel, UiKit.fullWidthLp(act, 4));

        final LinearLayout cardsBox = new LinearLayout(act);
        cardsBox.setOrientation(LinearLayout.VERTICAL);
        body.addView(cardsBox, UiKit.fullWidthLp(act, 0));

        renderVehCards(act, p, catalog, all, activeFilter,
                vehSearchMode, vehSearchQuery, tvCnt, cardsBox, onChanged);

        for (int mi = 0; mi < modes.length; mi++) {
            final String md = modes[mi];
            modeBtns[mi].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    vehSearchMode = md;
                    for (int k = 0; k < modes.length; k++) {
                        styleVehModeChip(act, p, modeBtns[k],
                                modes[k].equals(vehSearchMode));
                    }
                    etSearch.setHint(vehSearchHint(vehSearchMode));
                    renderVehCards(act, p, catalog, all, activeFilter,
                            vehSearchMode, vehSearchQuery, tvCnt,
                            cardsBox, onChanged);
                }
            });
        }

        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(
                    CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(
                    CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                vehSearchQuery = s == null ? "" : s.toString();
                renderVehCards(act, p, catalog, all, activeFilter,
                        vehSearchMode, vehSearchQuery, tvCnt,
                        cardsBox, onChanged);
            }
        });

        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                etSearch.setText("");
            }
        });

        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                vehSearchOpen = !vehSearchOpen;
                styleVehSearchBtn(act, p, btnSearch, vehSearchOpen);
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager)
                        act.getSystemService(
                                android.content.Context.INPUT_METHOD_SERVICE);
                if (vehSearchOpen) {
                    searchPanel.setVisibility(View.VISIBLE);
                    etSearch.requestFocus();
                    if (imm != null) {
                        imm.showSoftInput(etSearch,
                                android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                    }
                } else {
                    if (imm != null && v.getWindowToken() != null) {
                        imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
                    }
                    searchPanel.setVisibility(View.GONE);
                    vehSearchQuery = "";
                    etSearch.setText("");
                }
            }
        });

        return body;
    }

    private static boolean matchesVehicleFilter(CatalogStore.Vehicle v, String f) {
        if (f == null || "All".equals(f)) return true;
        if ("In Stock".equals(f)) return "In Stock".equalsIgnoreCase(v.stock);
        if ("TD Ready".equals(f)) return v.tdAvailable;
        if ("EV / Hybrid".equals(f)) return "EV".equalsIgnoreCase(v.fuel) || "Hybrid".equalsIgnoreCase(v.fuel);
        return v.fuel.equalsIgnoreCase(f);
    }

    private static LinearLayout buildVehicleCard(final Activity act, final CatalogStore catalog,
                                                 final CatalogStore.Vehicle v, final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 14), UiKit.dp(act, 14), UiKit.dp(act, 14));
        card.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 16)));

        LinearLayout top = new LinearLayout(act);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        int pCnt = VehiclePhotoHelper.photoCount(
                v.photoFrontB64, v.photoSideB64, v.photoBackB64);
        View vThumb = VehiclePhotoHelper.buildThumbView(
                act, p, v.photoFrontB64, 58, 12, pCnt,
                new View.OnClickListener() {
                    @Override public void onClick(View vw) {
                        if (VehiclePhotoHelper.photoCount(
                                v.photoFrontB64, v.photoSideB64, v.photoBackB64) == 0) {
                            VehiclePhotoHelper.showPhotoManagerDialog(
                                    act, catalog, v.id, onChanged);
                        } else {
                            VehiclePhotoHelper.showGalleryViewer(
                                    act, p, v.displayLabel(),
                                    v.photoFrontB64, v.photoSideB64, v.photoBackB64, 0,
                                    new Runnable() {
                                        @Override public void run() {
                                            VehiclePhotoHelper.showPhotoManagerDialog(
                                                    act, catalog, v.id, onChanged);
                                        }
                                    });
                        }
                    }
                });
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(
                UiKit.dp(act, 58), UiKit.dp(act, 58));
        thLp.rightMargin = UiKit.dp(act, 11);
        top.addView(vThumb, thLp);

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);

        TextView tvModel = new TextView(act);
        tvModel.setText(v.displayLabel());
        tvModel.setTextColor(p.text);
        tvModel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        tvModel.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        info.addView(tvModel);

        String meta = v.fuel + (v.price.isEmpty() ? "" : " • " + v.price);
        TextView tvMeta = new TextView(act);
        tvMeta.setText(meta);
        tvMeta.setTextColor(p.subtext);
        tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        info.addView(tvMeta);

        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean inStock = "In Stock".equalsIgnoreCase(v.stock);
        int stColor = inStock ? p.ok : p.accent;
        int stBg = Color.argb(p.isLight ? 32 : 48, Color.red(stColor), Color.green(stColor), Color.blue(stColor));
        top.addView(pillBadge(act, v.stock, stBg, stColor));
        card.addView(top, UiKit.fullWidthLp(act, 10));

        if (!v.notes.isEmpty()) {
            TextView tvNotes = new TextView(act);
            tvNotes.setText(v.notes);
            tvNotes.setTextColor(p.subtext);
            tvNotes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tvNotes.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 7), UiKit.dp(act, 10), UiKit.dp(act, 7));
            tvNotes.setBackground(UiKit.roundedRect(p.inputBg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 10)));
            card.addView(tvNotes, UiKit.fullWidthLp(act, 8));
        }

        card.addView(EnquiryDialogs.buildYnRow(act, p, "Test Drive Car Available", v.tdAvailable,
                new EnquiryDialogs.BoolCallback() {
                    @Override
                    public void onChanged(boolean value) {
                        if (v.tdAvailable != value) {
                            catalog.updateVehicleTd(v.id, value);
                            if (onChanged != null) onChanged.run();
                        }
                    }
                }), UiKit.fullWidthLp(act, 10));

        LinearLayout acts = new LinearLayout(act);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        acts.addView(smallBtn(act, pCnt > 0 ? "Photos (" + pCnt + ")" : "Photos",
                p.inputBg, p.accent, p.accent, new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                VehiclePhotoHelper.showPhotoManagerDialog(
                        act, catalog, v.id, onChanged);
            }
        }), btnGap(act));
        acts.addView(smallBtn(act, "Edit", p.inputBg, p.text, p.border, new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showVehicleDialog(act, catalog, v, new VehicleSavedCb() {
                    @Override
                    public void onSaved(String displayLabel) {
                        if (onChanged != null) onChanged.run();
                    }
                });
            }
        }), btnGap(act));

        int errBg = Color.argb(p.isLight ? 30 : 48, Color.red(p.err), Color.green(p.err), Color.blue(p.err));
        acts.addView(smallBtn(act, "Delete", errBg, p.err, 0, new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                confirmDeleteSimple(act, p, "Delete Vehicle?", "Remove " + v.displayLabel() + " from Vehicles catalog?",
                        new Runnable() {
                            @Override
                            public void run() {
                                catalog.deleteVehicle(v.id);
                                Toast.makeText(act, "Vehicle deleted", Toast.LENGTH_SHORT).show();
                                if (onChanged != null) onChanged.run();
                            }
                        });
            }
        }));
        card.addView(acts);
        return card;
    }

    public static void showVehicleDialog(final Activity act, final CatalogStore catalog,
                                         final CatalogStore.Vehicle existing, final VehicleSavedCb cb) {
        final boolean isEdit = existing != null;
        final ThemeEngine.Palette p = ThemeEngine.current(act);

        final ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12), UiKit.dp(act, 18), UiKit.dp(act, 28));
        sv.addView(form);

        final Spinner spBrand = new Spinner(act);
        spBrand.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        final EditText etBrandCustom = UiKit.input(act, "Type brand name (e.g. Skoda)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        final Spinner spModel = new Spinner(act);
        spModel.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        final EditText etModelCustom = UiKit.input(act, "Type model name (e.g. Kylaq)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        final Spinner spVariant = new Spinner(act);
        spVariant.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        final EditText etVariantCustom = UiKit.input(act, "Type variant (e.g. Signature+ 1.0 TSI AT)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        final Spinner spFuel = simpleSpinner(act, p, FUEL_LIST, isEdit ? existing.fuel : "Petrol");
        final EditText etPrice = UiKit.input(act, "On-road price (optional, e.g. 14.5L)", InputType.TYPE_CLASS_TEXT);
        final Spinner spStock = simpleSpinner(act, p, STOCK_LIST, isEdit ? existing.stock : "In Stock");
        final EditText etNotes = UiKit.input(act, "Notes / offers (optional)", InputType.TYPE_CLASS_TEXT);

        if (isEdit) {
            etPrice.setText(existing.price);
            etNotes.setText(existing.notes);
        }

        final List<String> brandOpts = new ArrayList<>();
        final List<String> modelOpts = new ArrayList<>();
        final List<String> variantOpts = new ArrayList<>();

        final String[] selBrandRef = {isEdit && !existing.brand.isEmpty() ? existing.brand : "Skoda"};
        final String[] selModelRef = {isEdit ? existing.model : ""};
        final String[] selVariantRef = {isEdit ? existing.variant : ""};
        final boolean[] programmatic = {false};

        final Runnable[] bindVariantsRef = new Runnable[1];
        final Runnable[] bindModelsRef = new Runnable[1];
        final Runnable[] bindBrandsRef = new Runnable[1];

        bindVariantsRef[0] = new Runnable() {
            @Override
            public void run() {
                String b = selBrandRef[0];
                String m = selModelRef[0];
                variantOpts.clear();
                if (!b.isEmpty() && !m.isEmpty()) {
                    variantOpts.addAll(catalog.getVariants(b, m));
                }
                variantOpts.add(OPT_NONE);
                variantOpts.add(OPT_CUSTOM);

                programmatic[0] = true;
                bindListAdapter(act, p, spVariant, variantOpts);
                int idx = indexOfIgnoreCase(variantOpts, selVariantRef[0]);
                if (idx >= 0 && !OPT_CUSTOM.equals(variantOpts.get(idx))) {
                    spVariant.setSelection(idx);
                    etVariantCustom.setVisibility(View.GONE);
                } else if (!selVariantRef[0].isEmpty()) {
                    spVariant.setSelection(variantOpts.size() - 1);
                    etVariantCustom.setVisibility(View.VISIBLE);
                    etVariantCustom.setText(selVariantRef[0]);
                } else if (isEdit && existing.variant.isEmpty() && m.equalsIgnoreCase(existing.model)) {
                    int noneIdx = indexOfIgnoreCase(variantOpts, OPT_NONE);
                    spVariant.setSelection(noneIdx >= 0 ? noneIdx : 0);
                    etVariantCustom.setVisibility(View.GONE);
                } else {
                    spVariant.setSelection(0);
                    if (variantOpts.size() > 2) {
                        selVariantRef[0] = variantOpts.get(0);
                    }
                    etVariantCustom.setVisibility(View.GONE);
                }
                programmatic[0] = false;
            }
        };

        bindModelsRef[0] = new Runnable() {
            @Override
            public void run() {
                String b = selBrandRef[0];
                modelOpts.clear();
                if (!b.isEmpty()) {
                    modelOpts.addAll(catalog.getModels(b));
                }
                modelOpts.add(OPT_CUSTOM);

                programmatic[0] = true;
                bindListAdapter(act, p, spModel, modelOpts);
                if (modelOpts.size() == 1) {
                    spModel.setSelection(0);
                    etModelCustom.setVisibility(View.VISIBLE);
                    if (!selModelRef[0].isEmpty()) etModelCustom.setText(selModelRef[0]);
                } else {
                    int idx = indexOfIgnoreCase(modelOpts, selModelRef[0]);
                    if (idx >= 0 && !OPT_CUSTOM.equals(modelOpts.get(idx))) {
                        spModel.setSelection(idx);
                        etModelCustom.setVisibility(View.GONE);
                    } else if (!selModelRef[0].isEmpty()) {
                        spModel.setSelection(modelOpts.size() - 1);
                        etModelCustom.setVisibility(View.VISIBLE);
                        etModelCustom.setText(selModelRef[0]);
                    } else {
                        spModel.setSelection(0);
                        selModelRef[0] = modelOpts.get(0);
                        etModelCustom.setVisibility(View.GONE);
                    }
                }
                programmatic[0] = false;
                bindVariantsRef[0].run();
            }
        };

        bindBrandsRef[0] = new Runnable() {
            @Override
            public void run() {
                brandOpts.clear();
                brandOpts.addAll(catalog.getBrands());
                brandOpts.add(OPT_CUSTOM);

                programmatic[0] = true;
                bindListAdapter(act, p, spBrand, brandOpts);
                int idx = indexOfIgnoreCase(brandOpts, selBrandRef[0]);
                if (idx >= 0 && !OPT_CUSTOM.equals(brandOpts.get(idx))) {
                    spBrand.setSelection(idx);
                    etBrandCustom.setVisibility(View.GONE);
                } else if (!selBrandRef[0].isEmpty() && brandOpts.size() > 1 && isEdit) {
                    spBrand.setSelection(brandOpts.size() - 1);
                    etBrandCustom.setVisibility(View.VISIBLE);
                    etBrandCustom.setText(selBrandRef[0]);
                } else if (brandOpts.size() > 1) {
                    spBrand.setSelection(0);
                    selBrandRef[0] = brandOpts.get(0);
                    etBrandCustom.setVisibility(View.GONE);
                } else {
                    spBrand.setSelection(0);
                    etBrandCustom.setVisibility(View.VISIBLE);
                }
                programmatic[0] = false;
                bindModelsRef[0].run();
            }
        };

        spBrand.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (programmatic[0] || pos < 0 || pos >= brandOpts.size()) return;
                String chosen = brandOpts.get(pos);
                if (OPT_CUSTOM.equals(chosen)) {
                    etBrandCustom.setVisibility(View.VISIBLE);
                    selBrandRef[0] = etBrandCustom.getText().toString().trim();
                } else {
                    etBrandCustom.setVisibility(View.GONE);
                    if (!chosen.equalsIgnoreCase(selBrandRef[0])) {
                        selBrandRef[0] = chosen;
                        selModelRef[0] = "";
                        selVariantRef[0] = "";
                        bindModelsRef[0].run();
                    }
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        spModel.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (programmatic[0] || pos < 0 || pos >= modelOpts.size()) return;
                String chosen = modelOpts.get(pos);
                if (OPT_CUSTOM.equals(chosen)) {
                    etModelCustom.setVisibility(View.VISIBLE);
                    selModelRef[0] = etModelCustom.getText().toString().trim();
                } else {
                    etModelCustom.setVisibility(View.GONE);
                    if (!chosen.equalsIgnoreCase(selModelRef[0])) {
                        selModelRef[0] = chosen;
                        selVariantRef[0] = "";
                        bindVariantsRef[0].run();
                    }
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        spVariant.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (programmatic[0] || pos < 0 || pos >= variantOpts.size()) return;
                String chosen = variantOpts.get(pos);
                if (OPT_CUSTOM.equals(chosen)) {
                    etVariantCustom.setVisibility(View.VISIBLE);
                } else {
                    etVariantCustom.setVisibility(View.GONE);
                    selVariantRef[0] = OPT_NONE.equals(chosen) ? "" : chosen;
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        bindBrandsRef[0].run();

        final boolean[] tdRef = {!isEdit || existing.tdAvailable};

        addHeaderWithAction(act, p, form, "Brand", "Add / Edit", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showManageOptionsDialog(act, catalog, CatalogStore.KIND_BRAND, "Manage Brands", new Runnable() {
                    @Override
                    public void run() {
                        bindBrandsRef[0].run();
                    }
                });
            }
        });
        form.addView(spBrand, UiKit.fullWidthLp(act, 6));
        form.addView(etBrandCustom, UiKit.fullWidthLp(act, 2));

        addHeaderWithAction(act, p, form, "Model Name *", "Add / Edit", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String curBrand = resolveSpinnerText(spBrand, etBrandCustom);
                if (curBrand.isEmpty()) {
                    Toast.makeText(act, "Select or type a Brand first", Toast.LENGTH_SHORT).show();
                    return;
                }
                catalog.addOption(CatalogStore.KIND_BRAND, curBrand);
                selBrandRef[0] = curBrand;
                showManageOptionsDialog(act, catalog, CatalogStore.kindModels(curBrand),
                        curBrand + " Models", new Runnable() {
                            @Override
                            public void run() {
                                bindModelsRef[0].run();
                            }
                        });
            }
        });
        form.addView(spModel, UiKit.fullWidthLp(act, 6));
        form.addView(etModelCustom, UiKit.fullWidthLp(act, 2));

        addHeaderWithAction(act, p, form, "Variant", "Add / Edit", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String curBrand = resolveSpinnerText(spBrand, etBrandCustom);
                String curModel = resolveSpinnerText(spModel, etModelCustom);
                if (curBrand.isEmpty() || curModel.isEmpty()) {
                    Toast.makeText(act, "Select Brand & Model first", Toast.LENGTH_SHORT).show();
                    return;
                }
                catalog.ensureVehicleOptionExists(curBrand, curModel, "");
                selBrandRef[0] = curBrand;
                selModelRef[0] = curModel;
                showManageOptionsDialog(act, catalog, CatalogStore.kindVariants(curBrand, curModel),
                        curModel + " Variants", new Runnable() {
                            @Override
                            public void run() {
                                bindVariantsRef[0].run();
                            }
                        });
            }
        });
        form.addView(spVariant, UiKit.fullWidthLp(act, 6));
        form.addView(etVariantCustom, UiKit.fullWidthLp(act, 2));

        addField(act, form, "Fuel Type", spFuel);
        addField(act, form, "On-Road Price", etPrice);
        addField(act, form, "Stock Status", spStock);

        final LinearLayout tdSlot = new LinearLayout(act);
        tdSlot.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tLp = UiKit.fullWidthLp(act, 4);
        tLp.topMargin = UiKit.dp(act, 12);
        form.addView(tdSlot, tLp);
        bindSingleTdRow(act, p, tdSlot, tdRef);

        addField(act, form, "Notes", etNotes);

        final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle(isEdit ? "Edit Vehicle" : "Add Vehicle")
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
                        String brand = resolveSpinnerText(spBrand, etBrandCustom);
                        String model = resolveSpinnerText(spModel, etModelCustom);
                        String variant = resolveSpinnerText(spVariant, etVariantCustom);
                        if (OPT_NONE.equals(variant)) variant = "";
                        if (model.isEmpty()) {
                            Toast.makeText(act, "Select or enter Model Name", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        catalog.ensureVehicleOptionExists(brand, model, variant);

                        CatalogStore.Vehicle veh = isEdit ? existing : new CatalogStore.Vehicle();
                        veh.brand = brand;
                        veh.model = model;
                        veh.variant = variant;
                        veh.fuel = FUEL_LIST[spFuel.getSelectedItemPosition()];
                        veh.price = etPrice.getText().toString().trim();
                        veh.stock = STOCK_LIST[spStock.getSelectedItemPosition()];
                        veh.tdAvailable = tdRef[0];
                        veh.notes = etNotes.getText().toString().trim();
                        catalog.saveVehicle(veh);
                        Toast.makeText(act, isEdit ? "Vehicle updated" : "Vehicle added", Toast.LENGTH_SHORT).show();
                        dlg.dismiss();
                        if (cb != null) cb.onSaved(veh.displayLabel());
                    }
                });
            }
        });
        dlg.show();
    }

    private static String resolveSpinnerText(Spinner sp, EditText customField) {
        if (sp.getSelectedItem() == null) {
            return customField.getText().toString().trim();
        }
        String sel = sp.getSelectedItem().toString().trim();
        if (OPT_CUSTOM.equals(sel)) {
            return customField.getText().toString().trim();
        }
        return sel;
    }

    private static int indexOfIgnoreCase(List<String> list, String target) {
        if (target == null || target.trim().isEmpty()) return -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equalsIgnoreCase(target.trim())) return i;
        }
        return -1;
    }

    private static void bindSingleTdRow(final Activity act, final ThemeEngine.Palette p,
                                        final LinearLayout slot, final boolean[] tdRef) {
        slot.removeAllViews();
        slot.addView(EnquiryDialogs.buildYnRow(act, p, "Test Drive Car Available", tdRef[0],
                new EnquiryDialogs.BoolCallback() {
                    @Override
                    public void onChanged(boolean value) {
                        if (tdRef[0] != value) {
                            tdRef[0] = value;
                            slot.post(new Runnable() {
                                @Override
                                public void run() {
                                    bindSingleTdRow(act, p, slot, tdRef);
                                }
                            });
                        }
                    }
                }));
    }

    // ---- MANAGE OPTIONS DIALOG (Sources, Purchase Types, Brands, Models, Variants) ----

    public static void showManageOptionsDialog(final Activity act, final CatalogStore catalog,
                                               final String kind, final String title,
                                               final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);

        final ScrollView sv = new ScrollView(act);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 12), UiKit.dp(act, 16), UiKit.dp(act, 20));
        sv.addView(root);

        LinearLayout addRow = new LinearLayout(act);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        addRow.setGravity(Gravity.CENTER_VERTICAL);

        final EditText etNew = UiKit.input(act, "Add new option...",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = UiKit.dp(act, 8);
        addRow.addView(etNew, etLp);

        TextView btnAdd = EnquiryViews.filledChip(act, p, "+ Add", null);
        addRow.addView(btnAdd);
        root.addView(addRow, UiKit.fullWidthLp(act, 14));

        final LinearLayout listBox = new LinearLayout(act);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        final Runnable[] renderHolder = new Runnable[1];
        renderHolder[0] = new Runnable() {
            @Override
            public void run() {
                listBox.removeAllViews();
                List<CatalogStore.OptionItem> items = catalog.getOptions(kind);
                if (items.isEmpty()) {
                    TextView empty = new TextView(act);
                    empty.setText("No saved items yet. Add one above.");
                    empty.setTextColor(p.subtext);
                    empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                    empty.setPadding(UiKit.dp(act, 6), UiKit.dp(act, 10), UiKit.dp(act, 6), UiKit.dp(act, 10));
                    listBox.addView(empty);
                    return;
                }
                for (final CatalogStore.OptionItem item : items) {
                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 10), UiKit.dp(act, 10), UiKit.dp(act, 10));
                    row.setBackground(UiKit.roundedRect(p.inputBg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 12)));

                    TextView tv = new TextView(act);
                    tv.setText(item.label);
                    tv.setTextColor(p.text);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
                    row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    row.addView(smallBtn(act, "Edit", p.card, p.accent, p.border, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showRenameOptionDialog(act, catalog, item, new Runnable() {
                                @Override
                                public void run() {
                                    renderHolder[0].run();
                                    if (onChanged != null) onChanged.run();
                                }
                            });
                        }
                    }), btnGap(act));

                    int errBg = Color.argb(p.isLight ? 30 : 48, Color.red(p.err), Color.green(p.err), Color.blue(p.err));
                    row.addView(smallBtn(act, "Del", errBg, p.err, 0, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (!catalog.deleteOption(item.id, kind)) {
                                Toast.makeText(act, "Keep at least one option", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            renderHolder[0].run();
                            if (onChanged != null) onChanged.run();
                        }
                    }));

                    listBox.addView(row, UiKit.fullWidthLp(act, 8));
                }
            }
        };
        renderHolder[0].run();

        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String txt = etNew.getText().toString().trim();
                if (txt.isEmpty()) {
                    Toast.makeText(act, "Type a name first", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!catalog.addOption(kind, txt)) {
                    Toast.makeText(act, "Option already exists", Toast.LENGTH_SHORT).show();
                    return;
                }
                etNew.setText("");
                renderHolder[0].run();
                if (onChanged != null) onChanged.run();
            }
        });

        final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle(title)
                .setView(sv)
                .setPositiveButton("Done", null)
                .create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                UiKit.enableDialogKeyboardScroll(dlg, sv);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
            }
        });
        dlg.show();
    }

    private static void showRenameOptionDialog(final Activity act, final CatalogStore catalog,
                                               final CatalogStore.OptionItem item, final Runnable onDone) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12), UiKit.dp(act, 18), UiKit.dp(act, 8));

        final EditText et = UiKit.input(act, "Option name",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        et.setText(item.label);
        et.setSelection(item.label.length());
        box.addView(et);

        final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Edit Option")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
                UiKit.enableDialogKeyboardScroll(dlg, null);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String val = et.getText().toString().trim();
                        if (!catalog.updateOption(item.id, item.kind, val)) {
                            Toast.makeText(act, "Enter a unique name", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        dlg.dismiss();
                        if (onDone != null) onDone.run();
                    }
                });
            }
        });
        dlg.show();
    }

    // ---- Shared Helpers ----

    private static void addHeaderWithAction(Activity act, ThemeEngine.Palette p, LinearLayout parent,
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

    private static void bindListAdapter(Activity act, final ThemeEngine.Palette p, Spinner sp, List<String> items) {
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

    private static LinearLayout emptyCard(Activity act, ThemeEngine.Palette p, String title,
                                          String desc, String ctaText, View.OnClickListener click) {
        LinearLayout empty = new LinearLayout(act);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 20), UiKit.dp(act, 18), UiKit.dp(act, 20));
        empty.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 16)));

        TextView t1 = new TextView(act);
        t1.setText(title);
        t1.setTextColor(p.text);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        empty.addView(t1);

        TextView t2 = new TextView(act);
        t2.setText(desc);
        t2.setTextColor(p.subtext);
        t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams dLp = UiKit.fullWidthLp(act, 14);
        dLp.topMargin = UiKit.dp(act, 4);
        empty.addView(t2, dLp);

        Button cta = UiKit.primaryButton(act, ctaText);
        cta.setOnClickListener(click);
        empty.addView(cta, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 46)));
        return empty;
    }

    private static TextView pillBadge(Activity act, String label, int bg, int fg) {
        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(UiKit.dp(act, 9), UiKit.dp(act, 4), UiKit.dp(act, 9), UiKit.dp(act, 4));
        tv.setBackground(UiKit.roundedRect(bg, 0, 0, UiKit.dp(act, 999)));
        return tv;
    }

    private static TextView smallBtn(Activity act, String label, int bg, int fg, int stroke, View.OnClickListener click) {
        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 7), UiKit.dp(act, 12), UiKit.dp(act, 7));
        tv.setBackground(UiKit.roundedRect(bg, stroke, stroke == 0 ? 0 : UiKit.dp(act, 1), UiKit.dp(act, 999)));
        tv.setOnClickListener(click);
        return tv;
    }

    private static LinearLayout.LayoutParams btnGap(Activity act) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = UiKit.dp(act, 6);
        return lp;
    }

    private static Spinner simpleSpinner(Activity act, final ThemeEngine.Palette p, String[] items, String sel) {
        Spinner sp = new Spinner(act);
        sp.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        List<String> list = new ArrayList<>();
        for (String s : items) list.add(s);
        bindListAdapter(act, p, sp, list);
        int idx = indexOfIgnoreCase(list, sel);
        if (idx >= 0) sp.setSelection(idx);
        return sp;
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

    private static void confirmDeleteSimple(Activity act, final ThemeEngine.Palette p,
                                            String title, String msg, final Runnable onConfirm) {
        final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle(title)
                .setMessage(msg)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        onConfirm.run();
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

    private static String vSafe(String x) {
        return x == null ? "" : x.trim();
    }

    private static String vehSearchHint(String mode) {
        if ("Model".equals(mode)) return "Search by model (e.g. Kushaq)...";
        if ("Variant".equals(mode)) return "Search by variant (e.g. DSG, Base)...";
        return "Search brand, model or variant...";
    }

    private static void styleVehSearchBtn(
            Activity act, ThemeEngine.Palette p, TextView btn, boolean open) {
        btn.setText(open ? "\u2715 Search" : "Search");
        btn.setTextColor(open ? EnquiryViews.onAccentColor(p.accent) : p.text);
        btn.setBackground(UiKit.roundedRect(
                open ? p.accent : p.card,
                open ? 0 : p.border,
                open ? 0 : UiKit.dp(act, 1),
                UiKit.dp(act, 999)));
    }

    private static void styleVehModeChip(
            Activity act, ThemeEngine.Palette p, TextView chip, boolean sel) {
        chip.setTextColor(sel ? EnquiryViews.onAccentColor(p.accent) : p.text);
        chip.setBackground(UiKit.roundedRect(
                sel ? p.accent : p.card,
                sel ? 0 : p.border,
                sel ? 0 : UiKit.dp(act, 1),
                UiKit.dp(act, 999)));
    }

    private static String vMatchTarget(CatalogStore.Vehicle v, String mode) {
        if ("Model".equals(mode)) return (vSafe(v.brand) + " " + vSafe(v.model));
        if ("Variant".equals(mode)) return vSafe(v.variant);
        return vSafe(v.displayLabel()) + " " + vSafe(v.fuel) + " " + vSafe(v.notes);
    }

    private static boolean vMatchesSearch(
            CatalogStore.Vehicle v, String mode, String rawQ) {
        String q = vSafe(rawQ).toLowerCase(java.util.Locale.US);
        if (q.isEmpty()) return true;
        String hay = vMatchTarget(v, mode).toLowerCase(java.util.Locale.US);
        String[] parts = q.split("\\s+");
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].isEmpty() && !hay.contains(parts[i])) return false;
        }
        return true;
    }

    private static void renderVehCards(
            final Activity act, final ThemeEngine.Palette p,
            final CatalogStore catalog, final List<CatalogStore.Vehicle> all,
            final String activeFilter, final String mode, final String rawQ,
            final TextView tvCnt, final LinearLayout cardsBox,
            final Runnable onChanged) {
        String q = vSafe(rawQ);
        List<CatalogStore.Vehicle> shown = new ArrayList<CatalogStore.Vehicle>();
        for (int i = 0; i < all.size(); i++) {
            CatalogStore.Vehicle v = all.get(i);
            if (!matchesVehicleFilter(v, activeFilter)) continue;
            if (!vMatchesSearch(v, mode, q)) continue;
            shown.add(v);
        }
        tvCnt.setText((q.isEmpty() ? "Showing " : "Found ")
                + shown.size() + " of " + all.size() + " vehicles");
        cardsBox.removeAllViews();
        if (shown.isEmpty()) {
            String t = all.isEmpty() ? "No vehicles added yet"
                    : q.isEmpty() ? "No matches for \"" + activeFilter + "\""
                    : "No vehicles match \"" + q + "\"";
            String d = all.isEmpty()
                    ? "Tap + Add Vehicle to pick Skoda models & variants from the dropdown (or add your own brands/models)."
                    : q.isEmpty() ? "Tap All or add a new vehicle model."
                    : "Try switching All / Model / Variant or tap All chip above.";
            cardsBox.addView(emptyCard(act, p, t, d, "+ Add Vehicle",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            showVehicleDialog(act, catalog, null, new VehicleSavedCb() {
                                @Override public void onSaved(String displayLabel) {
                                    if (onChanged != null) onChanged.run();
                                }
                            });
                        }
                    }));
        } else {
            for (int i = 0; i < shown.size(); i++) {
                cardsBox.addView(buildVehicleCard(act, catalog, shown.get(i), onChanged),
                        UiKit.fullWidthLp(act, 12));
            }
        }
    }
    private static String cSafe(String x) { return x == null ? "" : x.trim(); }
    private static void styleCustSearchBtn(Activity act, ThemeEngine.Palette p, TextView btn, boolean open) {
        btn.setText(open ? "\u2715 Search" : "Search");
        btn.setTextColor(open ? EnquiryViews.onAccentColor(p.accent) : p.text);
        btn.setBackground(UiKit.roundedRect(open ? p.accent : p.card, open ? 0 : p.border, open ? 0 : UiKit.dp(act, 1), UiKit.dp(act, 999)));
    }
    private static boolean matchesCustSearch(CatalogStore.Customer cu, String rawQ) {
        String q = cSafe(rawQ); if (q.isEmpty()) return true;
        String onlyPh = q.replaceAll("[+0-9\\s\\-()]", ""), qd = q.replaceAll("[^0-9]", "");
        if (onlyPh.isEmpty() && !qd.isEmpty()) {
            String pd = cSafe(cu.phone).replaceAll("[^0-9]", "");
            if (pd.contains(qd)) return true;
            String qc = qd; while (qc.length() > 10 && qc.startsWith("0")) qc = qc.substring(1);
            if (qc.length() == 12 && qc.startsWith("91")) qc = qc.substring(2);
            if (!qc.isEmpty() && pd.contains(qc)) return true;
        }
        String ql = q.toLowerCase(java.util.Locale.US);
        return cSafe(cu.name).toLowerCase(java.util.Locale.US).contains(ql) || cSafe(cu.phone).toLowerCase(java.util.Locale.US).contains(ql)
                || cSafe(cu.city).toLowerCase(java.util.Locale.US).contains(ql) || cSafe(cu.notes).toLowerCase(java.util.Locale.US).contains(ql);
    }
    private static void renderCustResults(final Activity act, final ThemeEngine.Palette p, final UserDb db, final EnquiryStore store,
            final CatalogStore catalog, java.util.List<CatalogStore.Customer> all, java.util.List<CatalogStore.Customer> chipList,
            String activeFilter, String rawQ, TextView tvCount, LinearLayout cardsBox, SharedCustomerHelper.NewEnqCb shCb,
            final Runnable onChanged, boolean allowFetch) {
        String q = cSafe(rawQ); cardsBox.removeAllViews();
        LinearLayout shHost = new LinearLayout(act); shHost.setOrientation(LinearLayout.VERTICAL);
        boolean incSh = db != null && (!q.isEmpty() || !"Favorite".equalsIgnoreCase(activeFilter));
        int[] shCnt = incSh ? SharedCustomerHelper.renderSectionFiltered(act, db, catalog, shHost, shCb, onChanged, q, allowFetch) : new int[]{0, 0};
        java.util.Set<String> hideSh = (incSh && db != null) ? SharedCustomerHelper.activePhoneSet(act, db) : new java.util.HashSet<String>();
        java.util.Set<String> seenAll = new java.util.HashSet<String>(), seenSh = new java.util.HashSet<String>();
        java.util.List<CatalogStore.Customer> uniqAll = new java.util.ArrayList<CatalogStore.Customer>();
        for (int i = 0; i < all.size(); i++) {
            CatalogStore.Customer x = all.get(i); String np = CatalogStore.normPhone(x.phone);
            if (np.length() >= 9 && (hideSh.contains(np) || !seenAll.add(np))) continue;
            uniqAll.add(x);
        }
        java.util.List<CatalogStore.Customer> src = q.isEmpty() ? chipList : uniqAll;
        java.util.List<CatalogStore.Customer> shown = new java.util.ArrayList<CatalogStore.Customer>();
        for (int i = 0; i < src.size(); i++) {
            CatalogStore.Customer x = src.get(i); String np = CatalogStore.normPhone(x.phone);
            if (np.length() >= 9 && (hideSh.contains(np) || !seenSh.add(np))) continue;
            if (q.isEmpty() || matchesCustSearch(x, q)) shown.add(x);
        }
        tvCount.setText((q.isEmpty() ? "Showing " : "Found ") + (shown.size() + shCnt[0]) + " of " + (uniqAll.size() + shCnt[1]) + " customers");
        if (shHost.getChildCount() > 0) cardsBox.addView(shHost, UiKit.fullWidthLp(act, 10));
        if (shown.isEmpty()) {
            boolean showEmpty = (!q.isEmpty() && shCnt[0] == 0) || (q.isEmpty() && (shCnt[0] == 0 || "Favorite".equalsIgnoreCase(activeFilter)));
            if (showEmpty) {
                LinearLayout em = new LinearLayout(act); em.setOrientation(LinearLayout.VERTICAL);
                em.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 20), UiKit.dp(act, 18), UiKit.dp(act, 20));
                em.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 16)));
                TextView e1 = new TextView(act); e1.setTextColor(p.text); e1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f); e1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                e1.setText(!q.isEmpty() ? "No matching customer" : "Favorite".equalsIgnoreCase(activeFilter) ? "No favorite customers" : "No customers yet");
                em.addView(e1); TextView e2 = new TextView(act); e2.setTextColor(p.subtext); e2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                e2.setText(!q.isEmpty() ? "No customer found for \"" + q + "\". Check phone, name or tap Clear." : "Tap + Customer to add your first contact.");
                LinearLayout.LayoutParams dLp = UiKit.fullWidthLp(act, 12); dLp.topMargin = UiKit.dp(act, 4); em.addView(e2, dLp);
                if (q.isEmpty()) em.addView(EnquiryViews.filledChip(act, p, "+ Add Customer", new View.OnClickListener() { @Override public void onClick(View v) { SharedCustomerHelper.openAdd(act, db, catalog, onChanged); } }), new LinearLayout.LayoutParams(-2, -2));
                cardsBox.addView(em, UiKit.fullWidthLp(act, 10));
            }
        } else {
            if (shHost.getChildCount() > 0) {
                TextView mh = new TextView(act); mh.setText("My Customers (" + shown.size() + ")");
                mh.setTextColor(p.subtext); mh.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f); mh.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                cardsBox.addView(mh, UiKit.fullWidthLp(act, 6));
            }
            for (int i = 0; i < shown.size(); i++) {
                final CatalogStore.Customer cu = shown.get(i);
                cardsBox.addView(buildCustomerCard(act, store, catalog, cu, onChanged), UiKit.fullWidthLp(act, 10));
            }
        }
    }
}
