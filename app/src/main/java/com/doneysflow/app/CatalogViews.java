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
    public static final String[] CUST_FILTERS = {"All", "With Enquiries", "No Enquiries"};
    public static final String[] VEH_FILTERS = {"All", "In Stock", "TD Ready", "Petrol", "Diesel", "EV / Hybrid", "CNG"};
    public static final String[] FUEL_LIST = {"Petrol", "Diesel", "CNG", "EV", "Hybrid"};
    public static final String[] STOCK_LIST = {"In Stock", "Booking Open", "Waitlist", "Out of Stock"};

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
                showCustomerDialog(act, catalog, null, onChanged);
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
            if ("With Enquiries".equals(activeFilter) && cnt == 0) continue;
            if ("No Enquiries".equals(activeFilter) && cnt > 0) continue;
            shown.add(cu);
        }

        TextView tvCnt = new TextView(act);
        tvCnt.setText("Showing " + shown.size() + " of " + all.size() + " customers");
        tvCnt.setTextColor(p.muted);
        tvCnt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        body.addView(tvCnt, UiKit.fullWidthLp(act, 10));

        if (shown.isEmpty()) {
            body.addView(emptyCard(act, p,
                    all.isEmpty() ? "No customers saved yet" : "No matches for \"" + activeFilter + "\"",
                    all.isEmpty()
                            ? "Add a customer here or create an enquiry — customers auto-sync into this directory."
                            : "Tap All or add a new customer.",
                    "+ Add Customer",
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showCustomerDialog(act, catalog, null, onChanged);
                        }
                    }));
        } else {
            for (CatalogStore.Customer cu : shown) {
                body.addView(buildCustomerCard(act, store, catalog, cu, onChanged), UiKit.fullWidthLp(act, 12));
            }
        }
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
        acts.addView(smallBtn(act, "SMS", p.inputBg, p.text, p.border, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.sendSms(act, cu.phone, "Hello " + cu.name + ", ");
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

        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12), UiKit.dp(act, 18), UiKit.dp(act, 14));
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

        final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
                .setTitle(isEdit ? "Edit Customer" : "Add Customer")
                .setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();

        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialog) {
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
                        CatalogStore.Customer cu = isEdit ? existing : new CatalogStore.Customer();
                        cu.name = nm;
                        cu.phone = ph;
                        cu.city = etCity.getText().toString().trim();
                        cu.notes = etNotes.getText().toString().trim();
                        catalog.saveCustomer(cu);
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
        sub.setText("Added models & variants auto-appear in New Enquiry dropdown");
        sub.setTextColor(p.subtext);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        body.addView(sub, UiKit.fullWidthLp(act, 14));

        LinearLayout actionRow = new LinearLayout(act);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.addView(EnquiryViews.filledChip(act, p, "+ Add Vehicle", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showVehicleDialog(act, catalog, null, new VehicleSavedCb() {
                    @Override
                    public void onSaved(String displayLabel) {
                        if (onChanged != null) onChanged.run();
                    }
                });
            }
        }));
        body.addView(actionRow, UiKit.fullWidthLp(act, 12));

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

        List<CatalogStore.Vehicle> all = catalog.getVehicles();
        List<CatalogStore.Vehicle> shown = new ArrayList<>();
        for (CatalogStore.Vehicle v : all) {
            if (matchesVehicleFilter(v, activeFilter)) shown.add(v);
        }

        TextView tvCnt = new TextView(act);
        tvCnt.setText("Showing " + shown.size() + " of " + all.size() + " vehicles");
        tvCnt.setTextColor(p.muted);
        tvCnt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        body.addView(tvCnt, UiKit.fullWidthLp(act, 10));

        if (shown.isEmpty()) {
            body.addView(emptyCard(act, p,
                    all.isEmpty() ? "No vehicles added yet" : "No matches for \"" + activeFilter + "\"",
                    all.isEmpty()
                            ? "Add your showroom car models & variants here so you can select them quickly from the dropdown in New Enquiry."
                            : "Tap All or add a new vehicle model.",
                    "+ Add Vehicle",
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showVehicleDialog(act, catalog, null, new VehicleSavedCb() {
                                @Override
                                public void onSaved(String displayLabel) {
                                    if (onChanged != null) onChanged.run();
                                }
                            });
                        }
                    }));
        } else {
            for (CatalogStore.Vehicle v : shown) {
                body.addView(buildVehicleCard(act, catalog, v, onChanged), UiKit.fullWidthLp(act, 12));
            }
        }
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
        top.setGravity(Gravity.TOP);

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

        ScrollView sv = new ScrollView(act);
        LinearLayout form = new LinearLayout(act);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12), UiKit.dp(act, 18), UiKit.dp(act, 14));
        sv.addView(form);

        final EditText etBrand = UiKit.input(act, "Brand (optional, e.g. Hyundai)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etModel = UiKit.input(act, "Model name (e.g. Creta)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText etVariant = UiKit.input(act, "Variant (e.g. SX(O) AT)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final Spinner spFuel = simpleSpinner(act, p, FUEL_LIST, isEdit ? existing.fuel : "Petrol");
        final EditText etPrice = UiKit.input(act, "On-road price (optional, e.g. 16.5L)", InputType.TYPE_CLASS_TEXT);
        final Spinner spStock = simpleSpinner(act, p, STOCK_LIST, isEdit ? existing.stock : "In Stock");
        final EditText etNotes = UiKit.input(act, "Notes / offers (optional)", InputType.TYPE_CLASS_TEXT);

        if (isEdit) {
            etBrand.setText(existing.brand);
            etModel.setText(existing.model);
            etVariant.setText(existing.variant);
            etPrice.setText(existing.price);
            etNotes.setText(existing.notes);
        }

        final boolean[] tdRef = {!isEdit || existing.tdAvailable};

        addField(act, form, "Brand", etBrand);
        addField(act, form, "Model Name *", etModel);
        addField(act, form, "Variant", etVariant);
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
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String model = etModel.getText().toString().trim();
                        if (model.isEmpty()) {
                            Toast.makeText(act, "Enter Model Name", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        CatalogStore.Vehicle veh = isEdit ? existing : new CatalogStore.Vehicle();
                        veh.brand = etBrand.getText().toString().trim();
                        veh.model = model;
                        veh.variant = etVariant.getText().toString().trim();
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

    // ---- MANAGE SOURCES & PURCHASE TYPES DIALOG ----

    public static void showManageOptionsDialog(final Activity act, final CatalogStore catalog,
                                               final String kind, final String title,
                                               final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);

        ScrollView sv = new ScrollView(act);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 12), UiKit.dp(act, 16), UiKit.dp(act, 12));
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

    // ---- Shared Small Helpers ----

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
        ArrayAdapter<String> ad = new ArrayAdapter<String>(act, android.R.layout.simple_spinner_item, items) {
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
        sp.setBackground(UiKit.roundedRect(p.inputBg, p.inputBorder, UiKit.dp(act, 1), UiKit.dp(act, 12)));
        for (int i = 0; i < items.length; i++) {
            if (items[i].equalsIgnoreCase(sel)) {
                sp.setSelection(i);
                break;
            }
        }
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
}
