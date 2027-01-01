package com.doneysflow.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class EnquiryViews {
    private static boolean enqSearchOpen = false;
    private static String enqSearchQuery = "";
    private static int lastChipScrollX = 0;
    public static final String[] FILTERS = {
            "All", "Due & Overdue", "Overdue", "Today", "\u2764\uFE0F Favorite",
            "Hot", "TD Yes", "TD Pending",
            "Exchange", "Warm", "Cold", "Booked", "Delivered", "Lost"
    };

    public interface FilterListener {
        void onFilterChanged(String newFilter);
        void onSortChanged(String newSort);
    }

    public static int onAccentColor(int accent) {
        double lum = 0.299 * Color.red(accent) + 0.587 * Color.green(accent) + 0.114 * Color.blue(accent);
        return lum > 170.0 ? Color.parseColor("#0F172A") : Color.WHITE;
    }

    public static void sortByNextDate(List<Enquiry> list) {
        sortList(list, "next_asc");
    }

    public static void sortList(List<Enquiry> list, final String mode) {
        Collections.sort(list, new Comparator<Enquiry>() {
            @Override
            public int compare(Enquiry a, Enquiry b) {
                if ("fu_desc".equals(mode)) {
                    return b.followUpDate.compareTo(a.followUpDate);
                }
                if ("name".equals(mode)) {
                    return a.name.compareToIgnoreCase(b.name);
                }
                String na = a.nextFollowUpDate.isEmpty() ? "9999-99-99" : a.nextFollowUpDate;
                String nb = b.nextFollowUpDate.isEmpty() ? "9999-99-99" : b.nextFollowUpDate;
                return na.compareTo(nb);
            }
        });
    }

    public static String nextSortMode(String current) {
        if ("next_asc".equals(current)) return "fu_desc";
        if ("fu_desc".equals(current)) return "name";
        return "next_asc";
    }

    public static String sortLabel(String mode) {
        if ("fu_desc".equals(mode)) return "Latest FU";
        if ("name".equals(mode)) return "A–Z";
        return "Soonest";
    }

    public static boolean matchesFilter(Enquiry e, String filter) {
        if (filter == null || "All".equals(filter)) return true;
        if ("\u2764\uFE0F Favorite".equals(filter)) return e.favorite;
        if ("Exchange".equals(filter)) return e.hasExchange;
        String dk = EnquiryStore.dueKind(e);
        if ("Due & Overdue".equals(filter)) return "overdue".equals(dk) || "today".equals(dk);
        if ("Today".equals(filter)) return "today".equals(dk);
        if ("Overdue".equals(filter)) return "overdue".equals(dk);
        if ("TD Yes".equals(filter)) return e.testDrive;
        if ("TD Pending".equals(filter)) return !e.testDrive && !"closed".equals(dk);
        return e.status.equalsIgnoreCase(filter);
    }

    public static LinearLayout buildEnquiriesTab(final Activity act, final EnquiryStore store,
                                                 final CatalogStore catalog,
                                                 final String activeFilter, final String activeSort,
                                                 final FilterListener fl, final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 14), UiKit.dp(act, 16), UiKit.dp(act, 24));

        TextView tvHead = new TextView(act);
        tvHead.setText("Enquiries & Follow-Ups");
        tvHead.setTextColor(p.text);
        tvHead.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        tvHead.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        body.addView(tvHead);

        TextView tvSub = new TextView(act);
        tvSub.setText("Follow-up dates, customer remarks & Test Drive");
        tvSub.setTextColor(p.subtext);
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        body.addView(tvSub, UiKit.fullWidthLp(act, 14));

        LinearLayout actionRow = new LinearLayout(act);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView btnAdd = filledChip(act, p, "+ Enquiry", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.showEnquiryDialog(act, store, catalog, null, onChanged);
            }
        });
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aLp.rightMargin = UiKit.dp(act, 8);
        actionRow.addView(btnAdd, aLp);

        TextView btnSort = outlinedChip(act, p, "Sort: " + sortLabel(activeSort), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fl.onSortChanged(nextSortMode(activeSort));
            }
        });
        actionRow.addView(btnSort);
        body.addView(actionRow, UiKit.fullWidthLp(act, 12));

        final HorizontalScrollView hsv = new HorizontalScrollView(act);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(act);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        final boolean[] scrollReady = {false};
        TextView selChip = null;
        for (final String f : FILTERS) {
            boolean sel = f.equals(activeFilter);
            View.OnClickListener click = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (scrollReady[0] || hsv.getScrollX() > 0) {
                        lastChipScrollX = hsv.getScrollX();
                    }
                    fl.onFilterChanged(f);
                }
            };
            TextView chip = sel ? filledChip(act, p, f, click) : outlinedChip(act, p, f, click);
            if (sel) selChip = chip;
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.rightMargin = UiKit.dp(act, 7);
            chips.addView(chip, cLp);
        }
        hsv.addView(chips);
        body.addView(hsv, UiKit.fullWidthLp(act, 14));
        hsv.getViewTreeObserver().addOnScrollChangedListener(
                new android.view.ViewTreeObserver.OnScrollChangedListener() {
            @Override public void onScrollChanged() {
                if (scrollReady[0]) lastChipScrollX = hsv.getScrollX();
            }
        });
        final TextView targetChip = selChip;
        hsv.post(new Runnable() {
            @Override public void run() {
                int x = lastChipScrollX;
                if (targetChip != null) {
                    int w = hsv.getWidth();
                    if (w > 0 && (targetChip.getLeft() < x || targetChip.getRight() > x + w)) {
                        x = targetChip.getLeft() - (w - targetChip.getWidth()) / 2;
                    }
                }
                hsv.scrollTo(Math.max(0, x), 0);
                scrollReady[0] = true;
            }
        });

        final List<Enquiry> all = store.getAll();

        LinearLayout cntRow = new LinearLayout(act);
        cntRow.setOrientation(LinearLayout.HORIZONTAL);
        cntRow.setGravity(Gravity.CENTER_VERTICAL);

        final TextView tvCount = new TextView(act);
        tvCount.setTextColor(p.muted);
        tvCount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        cntRow.addView(tvCount, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView btnSearch = new TextView(act);
        btnSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        btnSearch.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnSearch.setPadding(UiKit.dp(act, 13), UiKit.dp(act, 6),
                UiKit.dp(act, 13), UiKit.dp(act, 6));
        styleEnqSearchBtn(act, p, btnSearch, enqSearchOpen);
        cntRow.addView(btnSearch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(cntRow, UiKit.fullWidthLp(act, 10));

        final LinearLayout searchPanel = new LinearLayout(act);
        searchPanel.setOrientation(LinearLayout.HORIZONTAL);
        searchPanel.setGravity(Gravity.CENTER_VERTICAL);
        searchPanel.setVisibility(enqSearchOpen ? View.VISIBLE : View.GONE);

        final android.widget.EditText etSearch = UiKit.input(
                act, "Enter phone number...",
                android.text.InputType.TYPE_CLASS_PHONE);
        etSearch.setSingleLine(true);
        if (!enqSearchQuery.isEmpty()) {
            etSearch.setText(enqSearchQuery);
            etSearch.setSelection(enqSearchQuery.length());
        }
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = UiKit.dp(act, 6);
        searchPanel.addView(etSearch, etLp);

        TextView btnClear = new TextView(act);
        btnClear.setText("Clear");
        btnClear.setTextColor(p.subtext);
        btnClear.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        btnClear.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnClear.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 11),
                UiKit.dp(act, 12), UiKit.dp(act, 11));
        btnClear.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));
        searchPanel.addView(btnClear, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(searchPanel, UiKit.fullWidthLp(act, 10));

        final LinearLayout cardsBox = new LinearLayout(act);
        cardsBox.setOrientation(LinearLayout.VERTICAL);
        body.addView(cardsBox, UiKit.fullWidthLp(act, 0));

        renderEnqCards(act, p, store, catalog, all, activeFilter, activeSort,
                enqSearchQuery, tvCount, cardsBox, onChanged);

        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(
                    CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(
                    CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                enqSearchQuery = s == null ? "" : s.toString();
                renderEnqCards(act, p, store, catalog, all, activeFilter,
                        activeSort, enqSearchQuery, tvCount, cardsBox, onChanged);
            }
        });

        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                etSearch.setText("");
            }
        });

        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                enqSearchOpen = !enqSearchOpen;
                styleEnqSearchBtn(act, p, btnSearch, enqSearchOpen);
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager)
                        act.getSystemService(
                                android.content.Context.INPUT_METHOD_SERVICE);
                if (enqSearchOpen) {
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
                    enqSearchQuery = "";
                    etSearch.setText("");
                }
            }
        });

        return body;
    }

    public static LinearLayout buildEnquiryCard(final Activity act, final EnquiryStore store,
                                                final CatalogStore catalog,
                                                final Enquiry e, final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        String dk = EnquiryStore.dueKind(e);
        boolean isOverdue = "overdue".equals(dk);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 14), UiKit.dp(act, 14), UiKit.dp(act, 14));
        card.setBackground(UiKit.roundedRect(
                p.card,
                isOverdue ? p.err : p.border,
                UiKit.dp(act, isOverdue ? 2 : 1),
                UiKit.dp(act, 16)));

        LinearLayout top = new LinearLayout(act);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);

        TextView tvCode = new TextView(act);
        tvCode.setText(e.code + (e.city.isEmpty() ? "" : " • " + e.city));
        tvCode.setTextColor(p.accent);
        tvCode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tvCode.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        info.addView(tvCode);

        TextView tvName = new TextView(act);
        tvName.setText(e.name);
        tvName.setTextColor(p.text);
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        tvName.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvName.setSingleLine(true);
        tvName.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(tvName);

        TextView tvModel = new TextView(act);
        tvModel.setText(e.model + (e.phone.isEmpty() ? "" : " • " + e.phone));
        tvModel.setTextColor(p.subtext);
        tvModel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
        info.addView(tvModel);

        top.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout badges = new LinearLayout(act);
        badges.setOrientation(LinearLayout.VERTICAL);
        badges.setGravity(Gravity.END);

        int[] sc = statusColors(p, e.status);
        TextView bStatus = badge(act, e.status, sc[0], sc[1]);
        LinearLayout.LayoutParams bsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bsLp.leftMargin = 0;
        bsLp.bottomMargin = UiKit.dp(act, 4);
        badges.addView(bStatus, bsLp);

        String dueTxt = "overdue".equals(dk) ? "Overdue"
                : "today".equals(dk) ? "Today"
                : "upcoming".equals(dk) ? "Upcoming"
                : "closed".equals(dk) ? "Closed" : "No Date";
        int[] dc = dueColors(p, dk);
        badges.addView(badge(act, dueTxt, dc[0], dc[1]),
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        
        TextView favBtn = new TextView(act);
        favBtn.setText(e.favorite ? "\u2764\uFE0F" : "\uD83E\uDD0D");
        favBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        favBtn.setPadding(UiKit.dp(act, 6), UiKit.dp(act, 2), UiKit.dp(act, 4), UiKit.dp(act, 2));
        favBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.updateFavorite(e.id, !e.favorite);
                if (onChanged != null) onChanged.run();
            }
        });
        top.addView(favBtn);
        LinearLayout.LayoutParams bgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bgLp.leftMargin = UiKit.dp(act, 6);
        top.addView(badges, bgLp);
        card.addView(top);

        if (!e.allottedByName.isEmpty() || !e.prevOwnerName.isEmpty()) {
            String at = "";
            if (!e.allottedByName.isEmpty()) at = "Allotted by " + e.allottedByName;
            if (!e.prevOwnerName.isEmpty()) {
                if (!at.isEmpty()) at += " \u2022 ";
                at += "Prev: " + e.prevOwnerName;
            }
            TextView tvAl = new TextView(act);
            tvAl.setText(at);
            tvAl.setTextColor(p.accent);
            tvAl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            tvAl.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams aLp = UiKit.fullWidthLp(act, 4);
            aLp.topMargin = UiKit.dp(act, 4);
            card.addView(tvAl, aLp);
        }
        LinearLayout dRow = new LinearLayout(act);
        dRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dRowLp = UiKit.fullWidthLp(act, 8);
        dRowLp.topMargin = UiKit.dp(act, 10);

        LinearLayout.LayoutParams lBoxLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lBoxLp.rightMargin = UiKit.dp(act, 4);
        LinearLayout.LayoutParams rBoxLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rBoxLp.leftMargin = UiKit.dp(act, 4);

        dRow.addView(miniBox(act, p, "FOLLOW-UP DATE", EnquiryStore.formatDate(e.followUpDate)), lBoxLp);
        dRow.addView(miniBox(act, p, "NEXT FOLLOW-UP", EnquiryStore.formatDate(e.nextFollowUpDate)), rBoxLp);
        card.addView(dRow, dRowLp);

        if (!e.subStatus.isEmpty() || !e.currentActivity.isEmpty()) {
            LinearLayout saRow = new LinearLayout(act);
            saRow.setOrientation(LinearLayout.HORIZONTAL);
            if (!e.subStatus.isEmpty() && !e.currentActivity.isEmpty()) {
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                slp.rightMargin = UiKit.dp(act, 4);
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                alp.leftMargin = UiKit.dp(act, 4);
                saRow.addView(miniBox(act, p, "CURRENT STATUS", e.subStatus), slp);
                saRow.addView(miniBox(act, p, "CURRENT ACTIVITY", e.currentActivity), alp);
            } else if (!e.subStatus.isEmpty()) {
                saRow.addView(miniBox(act, p, "CURRENT STATUS", e.subStatus),
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            } else {
                saRow.addView(miniBox(act, p, "CURRENT ACTIVITY", e.currentActivity),
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            card.addView(saRow, UiKit.fullWidthLp(act, 8));
        }
        card.addView(miniBox(act, p, "CUSTOMER REMARKS",
                e.remark.isEmpty() ? "No remark added yet." : e.remark), UiKit.fullWidthLp(act, 8));
        if (e.hasExchange) {
            String exS = ExchangeHelper.formatSummary(
                    e.exchangeModel, e.exchangeYear, e.exchangeKm, e.exchangeValue,
                    e.exchangeOwnership, e.exchangeRemark);
            card.addView(ExchangeHelper.buildInfoBox(act, p, exS),
                    UiKit.fullWidthLp(act, 8));
        }

        card.addView(EnquiryDialogs.buildYnRow(act, p, "Test Drive", e.testDrive, new EnquiryDialogs.BoolCallback() {
            @Override
            public void onChanged(boolean value) {
                if (e.testDrive != value) {
                    store.updateToggle(e.id, true, value);
                    if (onChanged != null) onChanged.run();
                }
            }
        }), UiKit.fullWidthLp(act, 10));

        HorizontalScrollView actScroll = new HorizontalScrollView(act);
        actScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout acts = new LinearLayout(act);
        acts.setOrientation(LinearLayout.HORIZONTAL);

        acts.addView(actionBtn(act, "Log Update", p.accent, onAccentColor(p.accent), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.showQuickLogDialog(act, store, e, onChanged);
            }
        }), actMargin(act));
        acts.addView(actionBtn(act, "Call", p.inputBg, p.text, p.border, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.dialPhone(act, e.phone);
            }
        }), actMargin(act));
        acts.addView(actionBtn(act, "WhatsApp", EnquiryDialogs.waBg(p), EnquiryDialogs.waFg(p), 0, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.openWhatsApp(act, e.phone, "Hello " + e.name + ", following up regarding " + e.model + ".");
            }
        }), actMargin(act));
        acts.addView(actionBtn(act, "PDF", p.inputBg, p.accent, p.border,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        PdfShareHelper.showEnquiryPdfOptions(
                                act, e, store.getLogs(e.id));
                    }
                }), actMargin(act));
        acts.addView(actionBtn(act, "Edit", p.inputBg, p.text, p.border, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.showEnquiryDialog(act, store, catalog, e, onChanged);
            }
        }), actMargin(act));

        int errBg = Color.argb(p.isLight ? 30 : 48, Color.red(p.err), Color.green(p.err), Color.blue(p.err));
        acts.addView(actionBtn(act, "Delete", errBg, p.err, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnquiryDialogs.confirmDelete(act, store, e, onChanged);
            }
        }));

        actScroll.addView(acts);
        card.addView(actScroll);
        return card;
    }

    public static LinearLayout buildPlaceholderTab(Activity act, String phaseTag, String title,
                                                   String desc, String[] items) {
        ThemeEngine.Palette p = ThemeEngine.current(act);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(act, 20), UiKit.dp(act, 18), UiKit.dp(act, 20), UiKit.dp(act, 28));

        TextView tvTitle = new TextView(act);
        tvTitle.setText(title);
        tvTitle.setTextColor(p.text);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        body.addView(tvTitle, UiKit.fullWidthLp(act, 16));

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 20), UiKit.dp(act, 18), UiKit.dp(act, 20));
        card.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 18)));

        int tagBg = Color.argb(p.isLight ? 28 : 44, Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent));
        TextView tvTag = badge(act, phaseTag, tagBg, p.accent);
        card.addView(tvTag, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvDesc = new TextView(act);
        tvDesc.setText(desc);
        tvDesc.setTextColor(p.subtext);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LinearLayout.LayoutParams dLp = UiKit.fullWidthLp(act, 14);
        dLp.topMargin = UiKit.dp(act, 10);
        card.addView(tvDesc, dLp);

        for (String item : items) {
            TextView row = new TextView(act);
            row.setText("•  " + item);
            row.setTextColor(p.text);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            card.addView(row, UiKit.fullWidthLp(act, 6));
        }

        body.addView(card);
        return body;
    }

    public static TextView filledChip(Activity act, ThemeEngine.Palette p, String label, View.OnClickListener click) {
        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextColor(onAccentColor(p.accent));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setSingleLine(true);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(UiKit.dp(act, 15), UiKit.dp(act, 8), UiKit.dp(act, 15), UiKit.dp(act, 8));
        tv.setBackground(UiKit.roundedRect(p.accent, 0, 0, UiKit.dp(act, 999)));
        tv.setOnClickListener(click);
        return tv;
    }

    public static TextView outlinedChip(Activity act, ThemeEngine.Palette p, String label, View.OnClickListener click) {
        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextColor(p.text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setSingleLine(true);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 8), UiKit.dp(act, 14), UiKit.dp(act, 8));
        tv.setBackground(UiKit.roundedRect(p.card, p.border, UiKit.dp(act, 1), UiKit.dp(act, 999)));
        tv.setOnClickListener(click);
        return tv;
    }

    private static LinearLayout miniBox(Activity act, ThemeEngine.Palette p, String label, String value) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 7), UiKit.dp(act, 10), UiKit.dp(act, 7));
        box.setBackground(UiKit.roundedRect(p.inputBg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 10)));

        TextView tvL = new TextView(act);
        tvL.setText(label);
        tvL.setTextColor(p.muted);
        tvL.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tvL.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvL.setLetterSpacing(0.06f);
        box.addView(tvL);

        TextView tvV = new TextView(act);
        tvV.setText(value);
        tvV.setTextColor(p.text);
        tvV.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = UiKit.dp(act, 2);
        box.addView(tvV, vLp);
        return box;
    }

    private static TextView badge(Activity act, String label, int bg, int fg) {
        TextView tv = new TextView(act);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setSingleLine(true);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(UiKit.dp(act, 9), UiKit.dp(act, 3), UiKit.dp(act, 9), UiKit.dp(act, 3));
        tv.setBackground(UiKit.roundedRect(bg, 0, 0, UiKit.dp(act, 999)));
        return tv;
    }

    private static TextView actionBtn(Activity act, String label, int bg, int fg, View.OnClickListener click) {
        return actionBtn(act, label, bg, fg, 0, click);
    }

    private static TextView actionBtn(Activity act, String label, int bg, int fg, int stroke, View.OnClickListener click) {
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

    private static LinearLayout.LayoutParams actMargin(Activity act) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = UiKit.dp(act, 6);
        return lp;
    }

    private static int[] statusColors(ThemeEngine.Palette p, String status) {
        int alpha = p.isLight ? 32 : 50;
        if ("Hot".equalsIgnoreCase(status)) {
            int c = Color.parseColor(p.isLight ? "#DC2626" : "#FB7185");
            return new int[]{Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c)), c};
        }
        if ("Warm".equalsIgnoreCase(status)) {
            int c = Color.parseColor(p.isLight ? "#D97706" : "#FBBF24");
            return new int[]{Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c)), c};
        }
        if ("Booked".equalsIgnoreCase(status) || "Delivered".equalsIgnoreCase(status)) {
            return new int[]{Color.argb(alpha, Color.red(p.ok), Color.green(p.ok), Color.blue(p.ok)), p.ok};
        }
        if ("Cold".equalsIgnoreCase(status)) {
            return new int[]{Color.argb(alpha, Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent)), p.accent};
        }
        return new int[]{p.inputBg, p.subtext};
    }

    private static int[] dueColors(ThemeEngine.Palette p, String dueKind) {
        int alpha = p.isLight ? 32 : 50;
        if ("overdue".equals(dueKind)) {
            return new int[]{Color.argb(alpha, Color.red(p.err), Color.green(p.err), Color.blue(p.err)), p.err};
        }
        if ("today".equals(dueKind)) {
            return new int[]{Color.argb(alpha, Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent)), p.accent};
        }
        return new int[]{p.inputBg, p.subtext};
    }

    private static String eSafe(String x) {
        return x == null ? "" : x.trim();
    }

    private static void styleEnqSearchBtn(
            Activity act, ThemeEngine.Palette p, TextView btn, boolean open) {
        btn.setText(open ? "\u2715 Search" : "Search");
        btn.setTextColor(open ? onAccentColor(p.accent) : p.text);
        btn.setBackground(UiKit.roundedRect(
                open ? p.accent : p.card,
                open ? 0 : p.border,
                open ? 0 : UiKit.dp(act, 1),
                UiKit.dp(act, 999)));
    }

    private static boolean matchesEnqSearch(Enquiry e, String rawQ) {
        String q = eSafe(rawQ);
        if (q.isEmpty()) return true;
        String qDigits = q.replaceAll("[^0-9]", "");
        String pDigits = e.phone == null ? "" : e.phone.replaceAll("[^0-9]", "");
        if (!qDigits.isEmpty()) {
            if (pDigits.contains(qDigits)) return true;
            String qCore = qDigits;
            while (qCore.length() > 10 && qCore.startsWith("0"))
                qCore = qCore.substring(1);
            if (qCore.length() == 12 && qCore.startsWith("91"))
                qCore = qCore.substring(2);
            if (!qCore.isEmpty() && pDigits.contains(qCore)) return true;
        }
        String ql = q.toLowerCase(java.util.Locale.US);
        return eSafe(e.name).toLowerCase(java.util.Locale.US).contains(ql)
                || eSafe(e.code).toLowerCase(java.util.Locale.US).contains(ql);
    }

    private static void renderEnqCards(
            final Activity act, final ThemeEngine.Palette p,
            final EnquiryStore store, final CatalogStore catalog,
            final List<Enquiry> all, final String activeFilter,
            final String activeSort, final String rawQ,
            final TextView tvCount, final LinearLayout cardsBox,
            final Runnable onChanged) {
        String q = eSafe(rawQ);
        List<Enquiry> shown = new ArrayList<Enquiry>();
        java.util.Set<String> seenEnqPh = new java.util.HashSet<String>();
        for (int i = 0; i < all.size(); i++) {
            Enquiry e = all.get(i);
            if (q.isEmpty()) {
                if (matchesFilter(e, activeFilter)) shown.add(e);
            } else {
                if (matchesEnqSearch(e, q)) { String enp = CatalogStore.normPhone(e.phone); if (enp.length() < 9 || seenEnqPh.add(enp)) shown.add(e); }
            }
        }
        sortList(shown, activeSort);
        tvCount.setText((q.isEmpty() ? "Showing " : "Found ")
                + shown.size() + " of " + all.size() + " enquiries");
        cardsBox.removeAllViews();
        if (shown.isEmpty()) {
            LinearLayout empty = new LinearLayout(act);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 20),
                    UiKit.dp(act, 18), UiKit.dp(act, 20));
            empty.setBackground(UiKit.roundedRect(p.card, p.border,
                    UiKit.dp(act, 1), UiKit.dp(act, 16)));
            TextView et1 = new TextView(act);
            et1.setText(all.isEmpty() ? "No enquiries yet"
                    : !q.isEmpty() ? "No matching customer"
                    : "No matches for \"" + activeFilter + "\"");
            et1.setTextColor(p.text);
            et1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            et1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            empty.addView(et1);
            TextView et2 = new TextView(act);
            et2.setText(all.isEmpty()
                    ? "Tap + Enquiry to add your first showroom lead."
                    : !q.isEmpty()
                    ? "No enquiry found for \"" + q + "\". Check the phone number or tap Clear."
                    : "Tap All or add a new enquiry to view more records.");
            et2.setTextColor(p.subtext);
            et2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            LinearLayout.LayoutParams dLp = UiKit.fullWidthLp(act, 14);
            dLp.topMargin = UiKit.dp(act, 4);
            empty.addView(et2, dLp);
            if (q.isEmpty()) {
                Button cta = UiKit.primaryButton(act, "+ New Enquiry");
                cta.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.showEnquiryDialog(act, store, catalog, null, onChanged);
                    }
                });
                empty.addView(cta, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 46)));
            }
            cardsBox.addView(empty);
        } else {
            for (int i = 0; i < shown.size(); i++) {
                final Enquiry e = shown.get(i);
                cardsBox.addView(buildEnquiryCard(act, store, catalog, e, onChanged), UiKit.fullWidthLp(act, 12));
            }
        }
    }
}
