package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VehicleLookupHelper {
    public static String vehTabSelectedLabel = "";
    public static boolean vehTabTeamMode = false;
    private static TeamAdminSync.TeamSnapshot cachedSnap = null;
    private static boolean loadingSnap = false;
    private static String teamLoadErr = "";
    private static boolean p2Expanded = true;
    private static boolean teamP2Expanded = true;

    private static final Set<String> STOP_WORDS = new HashSet<String>(
            Arrays.asList("car", "new", "old", "all", "std", "pro", "base",
                    "top", "petrol", "diesel", "cng", "ev", "hybrid", "auto",
                    "manual", "plus", "line", "edition"));

    public static class LookupVehicle {
        public long localId = -1L;
        public String label = "";
        public String brand = "";
        public String model = "";
        public String variant = "";
        public String fuel = "";
        public String stock = "";
        public String photoFront = "";
        public String photoSide = "";
        public String photoBack = "";
        public int curCount = 0;
        public int prevCount = 0;
    }

    public static class MatchEntry {
        public Enquiry localEnq;
        public TeamAdminSync.TeamEnquiry teamEnq;
        public boolean isSwitched = false;
        public boolean isRemarkMention = false;
        public String prevLabel = "";
        public String prevDate = "";
        public String remarkSnippet = "";
    }

    public interface PickCb {
        void onPicked(LookupVehicle v);
    }

    public interface TeamCardCb {
        void onLog(TeamAdminSync.TeamEnquiry e);
        void onAllot(TeamAdminSync.TeamEnquiry e);
        void onEdit(TeamAdminSync.TeamEnquiry e);
        void onDelete(TeamAdminSync.TeamEnquiry e);
        void onToggleFav(TeamAdminSync.TeamEnquiry e);
        void onPdf(TeamAdminSync.TeamEnquiry e);
        void onReload();
    }

    public static String appendPrevModel(
            String existing, String oldModel, String isoDate) {
        String cleanOld = safe(oldModel).replace("|", "/").replace("\n", " ").trim();
        if (cleanOld.isEmpty()) return safe(existing);
        String dt = safe(isoDate);
        List<String> lines = new ArrayList<String>();
        String ex = safe(existing);
        if (!ex.isEmpty()) {
            String[] parts = ex.split("\n");
            for (int i = 0; i < parts.length; i++) {
                String ln = safe(parts[i]);
                if (!ln.isEmpty()) lines.add(ln);
            }
        }
        if (!lines.isEmpty()) {
            String last = lines.get(lines.size() - 1);
            int bar = last.indexOf('|');
            String lastModel = bar >= 0 ? last.substring(0, bar).trim() : last.trim();
            if (lastModel.equalsIgnoreCase(cleanOld)) return ex;
        }
        lines.add(cleanOld + (dt.isEmpty() ? "" : "|" + dt));
        while (lines.size() > 15) lines.remove(0);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append("\n");
            sb.append(lines.get(i));
        }
        return sb.toString();
    }

    private static String[] findPrevMatch(String prevModelsRaw, LookupVehicle lv) {
        String raw = safe(prevModelsRaw);
        if (raw.isEmpty()) return null;
        String[] lines = raw.split("\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String ln = safe(lines[i]);
            if (ln.isEmpty()) continue;
            int bar = ln.indexOf('|');
            String m = bar >= 0 ? ln.substring(0, bar).trim() : ln;
            String d = bar >= 0 ? ln.substring(bar + 1).trim() : "";
            if (matchesModelText(m, lv)) return new String[]{m, d};
        }
        return null;
    }

    public static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.US)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    public static boolean matchesModelText(String enquiryModel, LookupVehicle lv) {
        String eN = norm(enquiryModel);
        if (eN.isEmpty() || lv == null) return false;
        String lblN = norm(lv.label);
        if (eN.equals(lblN)) return true;

        String bN = norm(lv.brand);
        String mN = norm(lv.model);
        String vN = norm(lv.variant);
        String mvN = norm(lv.model + " " + lv.variant);
        String bmN = norm(lv.brand + " " + lv.model);
        String bmvN = norm(lv.brand + " " + lv.model + " " + lv.variant);

        if (!vN.isEmpty()) {
            return eN.equals(bmvN) || eN.equals(mvN);
        }
        return eN.equals(bmN) || (!mN.isEmpty() && eN.equals(mN))
                || (!bN.isEmpty() && eN.equals(norm(bN + " " + mN)));
    }

    private static String findRemarkMention(
            String primaryRemark, List<String> extraRemarks, LookupVehicle lv) {
        String token = safe(lv.model);
        if (token.length() < 3) return null;
        if (STOP_WORDS.contains(token.toLowerCase(Locale.US))) {
            token = safe(lv.brand + " " + lv.model);
        }
        if (token.length() < 3) return null;
        Pattern pat = Pattern.compile("\\b" + Pattern.quote(token) + "\\b",
                Pattern.CASE_INSENSITIVE);
        String hit = snippetIn(primaryRemark, pat);
        if (hit != null) return hit;
        if (extraRemarks != null) {
            for (int i = 0; i < extraRemarks.size(); i++) {
                hit = snippetIn(extraRemarks.get(i), pat);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static String snippetIn(String text, Pattern pat) {
        String t = safe(text);
        if (t.isEmpty()) return null;
        Matcher m = pat.matcher(t);
        if (!m.find()) return null;
        int start = Math.max(0, m.start() - 22);
        int end = Math.min(t.length(), m.end() + 34);
        String snip = t.substring(start, end).replace("\n", " ").trim();
        if (start > 0) snip = "..." + snip;
        if (end < t.length()) snip = snip + "...";
        return snip;
    }

    public static List<LookupVehicle> buildLocalVehicleList(
            CatalogStore catalog, EnquiryStore store) {
        List<LookupVehicle> out = new ArrayList<LookupVehicle>();
        if (catalog == null) return out;
        List<CatalogStore.Vehicle> vehs = catalog.getVehicles();
        List<Enquiry> enqs = store != null ? store.getAll() : new ArrayList<Enquiry>();
        Map<Long, List<String>> logMap = new HashMap<Long, List<String>>();
        if (store != null) {
            for (int i = 0; i < enqs.size(); i++) {
                Enquiry e = enqs.get(i);
                List<Enquiry.FollowUpLog> ls = store.getLogs(e.id);
                List<String> rms = new ArrayList<String>();
                for (int j = 0; j < ls.size(); j++) rms.add(ls.get(j).remark);
                logMap.put(e.id, rms);
            }
        }
        for (int i = 0; i < vehs.size(); i++) {
            CatalogStore.Vehicle v = vehs.get(i);
            LookupVehicle lv = new LookupVehicle();
            lv.localId = v.id;
            lv.label = v.displayLabel();
            lv.brand = safe(v.brand);
            lv.model = safe(v.model);
            lv.variant = safe(v.variant);
            lv.fuel = safe(v.fuel);
            lv.stock = safe(v.stock);
            lv.photoFront = safe(v.photoFrontB64);
            lv.photoSide = safe(v.photoSideB64);
            lv.photoBack = safe(v.photoBackB64);
            int[] cnt = countLocalMatches(lv, enqs, logMap);
            lv.curCount = cnt[0];
            lv.prevCount = cnt[1];
            out.add(lv);
        }
        return out;
    }

    private static int[] countLocalMatches(
            LookupVehicle lv, List<Enquiry> enqs, Map<Long, List<String>> logMap) {
        int p1 = 0, p2 = 0;
        for (int i = 0; i < enqs.size(); i++) {
            Enquiry e = enqs.get(i);
            if (matchesModelText(e.model, lv)) { p1++; continue; }
            if (findPrevMatch(e.prevModels, lv) != null) { p2++; continue; }
            if (findRemarkMention(e.remark, logMap.get(e.id), lv) != null) p2++;
        }
        return new int[]{p1, p2};
    }

    public static List<LookupVehicle> buildTeamVehicleList(
            TeamAdminSync.TeamSnapshot snap, CatalogStore localCatalog) {
        Map<String, LookupVehicle> byKey = new HashMap<String, LookupVehicle>();
        List<LookupVehicle> order = new ArrayList<LookupVehicle>();
        if (localCatalog != null) {
            List<CatalogStore.Vehicle> loc = localCatalog.getVehicles();
            for (int i = 0; i < loc.size(); i++) {
                CatalogStore.Vehicle v = loc.get(i);
                mergeVeh(byKey, order, v.id, v.displayLabel(),
                        v.brand, v.model, v.variant, v.fuel, v.stock,
                        v.photoFrontB64, v.photoSideB64, v.photoBackB64);
            }
        }
        if (snap != null) {
            for (int i = 0; i < snap.vehicles.size(); i++) {
                TeamAdminSync.TeamVehicle tv = snap.vehicles.get(i);
                mergeVeh(byKey, order, -1L, tv.displayLabel(),
                        tv.brand, tv.model, tv.variant, tv.fuel, tv.stock,
                        tv.photoFrontB64, tv.photoSideB64, tv.photoBackB64);
            }
            Map<String, List<String>> logMap = buildTeamLogMap(snap);
            for (int i = 0; i < order.size(); i++) {
                LookupVehicle lv = order.get(i);
                int p1 = 0, p2 = 0;
                for (int j = 0; j < snap.enquiries.size(); j++) {
                    TeamAdminSync.TeamEnquiry e = snap.enquiries.get(j);
                    if (matchesModelText(e.model, lv)) { p1++; continue; }
                    if (findPrevMatch(e.prevModels, lv) != null) { p2++; continue; }
                    if (findRemarkMention(e.remark, logMap.get(e.syncUid), lv) != null) p2++;
                }
                lv.curCount = p1;
                lv.prevCount = p2;
            }
        }
        return order;
    }

    private static void mergeVeh(
            Map<String, LookupVehicle> byKey, List<LookupVehicle> order,
            long localId, String label, String brand, String model,
            String variant, String fuel, String stock,
            String pf, String ps, String pb) {
        String key = norm(label);
        if (key.isEmpty()) return;
        LookupVehicle ex = byKey.get(key);
        if (ex == null) {
            LookupVehicle lv = new LookupVehicle();
            lv.localId = localId;
            lv.label = safe(label);
            lv.brand = safe(brand);
            lv.model = safe(model);
            lv.variant = safe(variant);
            lv.fuel = safe(fuel);
            lv.stock = safe(stock);
            lv.photoFront = safe(pf);
            lv.photoSide = safe(ps);
            lv.photoBack = safe(pb);
            byKey.put(key, lv);
            order.add(lv);
        } else {
            if (ex.localId <= 0 && localId > 0) ex.localId = localId;
            if (ex.photoFront.isEmpty() && !safe(pf).isEmpty()) ex.photoFront = safe(pf);
            if (ex.photoSide.isEmpty() && !safe(ps).isEmpty()) ex.photoSide = safe(ps);
            if (ex.photoBack.isEmpty() && !safe(pb).isEmpty()) ex.photoBack = safe(pb);
        }
    }

    private static Map<String, List<String>> buildTeamLogMap(
            TeamAdminSync.TeamSnapshot snap) {
        Map<String, List<String>> map = new HashMap<String, List<String>>();
        if (snap == null) return map;
        for (int i = 0; i < snap.logs.size(); i++) {
            TeamAdminSync.TeamLog tl = snap.logs.get(i);
            String eu = safe(tl.enquiryUid);
            if (eu.isEmpty()) continue;
            List<String> list = map.get(eu);
            if (list == null) {
                list = new ArrayList<String>();
                map.put(eu, list);
            }
            list.add(tl.remark);
        }
        return map;
    }

    private static LookupVehicle findByLabel(
            List<LookupVehicle> list, String label) {
        String key = norm(label);
        if (key.isEmpty()) return null;
        for (int i = 0; i < list.size(); i++) {
            if (norm(list.get(i).label).equals(key)) return list.get(i);
        }
        return null;
    }

    private static LookupVehicle findVehicleForEnqModel(
            List<LookupVehicle> list, String modelLabel) {
        if (list == null || safe(modelLabel).isEmpty()) return null;
        for (int i = 0; i < list.size(); i++) {
            if (matchesModelText(modelLabel, list.get(i))) return list.get(i);
        }
        return null;
    }

    public static void showPickerDialog(
            final Activity act, final ThemeEngine.Palette p,
            final List<LookupVehicle> vehicles, final PickCb cb) {
        if (vehicles == null || vehicles.isEmpty()) {
            Toast.makeText(act, "No vehicles added in catalog yet",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 12),
                UiKit.dp(act, 16), UiKit.dp(act, 8));

        final EditText etQ = UiKit.input(act, "Filter vehicle / variant...",
                InputType.TYPE_CLASS_TEXT);
        etQ.setSingleLine(true);
        root.addView(etQ, UiKit.fullWidthLp(act, 10));

        ScrollView sv = new ScrollView(act);
        final LinearLayout listBox = new LinearLayout(act);
        listBox.setOrientation(LinearLayout.VERTICAL);
        sv.addView(listBox);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 360));
        root.addView(sv, svLp);

        final AlertDialog[] dlgRef = new AlertDialog[1];
        final Runnable fill = new Runnable() {
            @Override
            public void run() {
                String q = norm(etQ.getText() == null ? "" : etQ.getText().toString());
                listBox.removeAllViews();
                int shown = 0;
                for (int i = 0; i < vehicles.size(); i++) {
                    final LookupVehicle lv = vehicles.get(i);
                    if (!q.isEmpty() && !norm(lv.label + " " + lv.fuel).contains(q)) {
                        continue;
                    }
                    shown++;
                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 9),
                            UiKit.dp(act, 10), UiKit.dp(act, 9));
                    row.setBackground(UiKit.roundedRect(p.inputBg, p.border,
                            UiKit.dp(act, 1), UiKit.dp(act, 12)));

                    View th = VehiclePhotoHelper.buildThumbView(
                            act, p, lv.photoFront, 46, 10,
                            VehiclePhotoHelper.photoCount(
                                    lv.photoFront, lv.photoSide, lv.photoBack),
                            null);
                    LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(
                            UiKit.dp(act, 46), UiKit.dp(act, 46));
                    thLp.rightMargin = UiKit.dp(act, 10);
                    row.addView(th, thLp);

                    LinearLayout info = new LinearLayout(act);
                    info.setOrientation(LinearLayout.VERTICAL);
                    TextView tvN = new TextView(act);
                    tvN.setText(lv.label);
                    tvN.setTextColor(p.text);
                    tvN.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.8f);
                    tvN.setTypeface(Typeface.create(
                            "sans-serif-medium", Typeface.BOLD));
                    info.addView(tvN);

                    String meta = (lv.fuel.isEmpty() ? "" : lv.fuel + " \u2022 ")
                            + lv.curCount + " active"
                            + (lv.prevCount > 0 ? " \u2022 " + lv.prevCount + " prev" : "");
                    TextView tvM = new TextView(act);
                    tvM.setText(meta);
                    tvM.setTextColor(lv.curCount > 0 ? p.accent : p.subtext);
                    tvM.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
                    info.addView(tvM);

                    row.addView(info, new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (dlgRef[0] != null) dlgRef[0].dismiss();
                            if (cb != null) cb.onPicked(lv);
                        }
                    });
                    listBox.addView(row, UiKit.fullWidthLp(act, 8));
                }
                if (shown == 0) {
                    TextView emp = new TextView(act);
                    emp.setText("No matching vehicles found.");
                    emp.setTextColor(p.subtext);
                    emp.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                    emp.setPadding(UiKit.dp(act, 4), UiKit.dp(act, 10),
                            UiKit.dp(act, 4), UiKit.dp(act, 10));
                    listBox.addView(emp);
                }
            }
        };
        fill.run();
        etQ.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { fill.run(); }
        });

        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Vehicle Lookup")
                .setView(root)
                .setNegativeButton("Cancel", null)
                .create();
        dlgRef[0] = dlg;
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(p.accent);
            }
        });
        dlg.show();
    }

    public static void renderVehiclesTabLookup(
            final Activity act, final ThemeEngine.Palette p,
            final UserDb db, final EnquiryStore store,
            final CatalogStore catalog, final LinearLayout host,
            final Runnable onChanged) {
        final boolean isAdmin = db != null && TeamAdminSync.isAdmin(act, db);
        final List<LookupVehicle> localVehs = buildLocalVehicleList(catalog, store);
        if (isAdmin && vehTabTeamMode && cachedSnap == null && !loadingSnap && teamLoadErr.isEmpty()) {
            loadingSnap = true;
            TeamAdminSync.fetchTeamDataAsync(
                    TeamAdminSync.isSuperAdmin(act, db),
                    new TeamAdminSync.DataCallback() {
                        @Override
                        public void onResult(boolean ok, TeamAdminSync.TeamSnapshot snap, String err) {
                            loadingSnap = false;
                            if (ok) {
                                cachedSnap = snap;
                                teamLoadErr = "";
                            } else {
                                teamLoadErr = (err == null || err.trim().isEmpty())
                                        ? "Could not load team enquiries." : err.trim();
                            }
                            if (!isDead(act) && onChanged != null) onChanged.run();
                        }
                    });
        }

        final List<LookupVehicle> activeVehList = (isAdmin && vehTabTeamMode && cachedSnap != null)
                ? buildTeamVehicleList(cachedSnap, catalog) : localVehs;
        final LookupVehicle sel = findByLabel(activeVehList, vehTabSelectedLabel);
        if (sel == null) {
            vehTabSelectedLabel = "";
            return;
        }

        host.addView(buildBanner(act, p, sel, isAdmin, vehTabTeamMode,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showPickerDialog(act, p, activeVehList, new PickCb() {
                            @Override public void onPicked(LookupVehicle lv) {
                                vehTabSelectedLabel = lv.label;
                                if (onChanged != null) onChanged.run();
                            }
                        });
                    }
                },
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        vehTabSelectedLabel = "";
                        vehTabTeamMode = false;
                        teamLoadErr = "";
                        if (onChanged != null) onChanged.run();
                    }
                },
                !isAdmin ? null : new Runnable() {
                    @Override public void run() {
                        vehTabTeamMode = !vehTabTeamMode;
                        teamLoadErr = "";
                        if (vehTabTeamMode) cachedSnap = null;
                        if (onChanged != null) onChanged.run();
                    }
                },
                sel.localId <= 0 ? null : new Runnable() {
                    @Override public void run() {
                        VehiclePhotoHelper.showPhotoManagerDialog(
                                act, catalog, sel.localId, onChanged);
                    }
                }), UiKit.fullWidthLp(act, 12));

        if (isAdmin && vehTabTeamMode) {
            if (!teamLoadErr.isEmpty() && cachedSnap == null) {
                LinearLayout errCard = simpleNotice(act, p, "Could not load team enquiries", teamLoadErr);
                TextView btnRetry = smallPill(act, "Retry", p.accent,
                        EnquiryViews.onAccentColor(p.accent), 0,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                teamLoadErr = "";
                                cachedSnap = null;
                                if (onChanged != null) onChanged.run();
                            }
                        });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = UiKit.dp(act, 8);
                errCard.addView(btnRetry, rlp);
                host.addView(errCard, UiKit.fullWidthLp(act, 10));
                return;
            }
            if (loadingSnap || cachedSnap == null) {
                host.addView(simpleNotice(act, p, "Loading team enquiries...",
                        "Fetching team leads & member DPs from cloud."));
                return;
            }
            renderTeamResults(act, p, cachedSnap, activeVehList, sel, host,
                    null, new Runnable() {
                        @Override public void run() {
                            cachedSnap = null;
                            teamLoadErr = "";
                            if (onChanged != null) onChanged.run();
                        }
                    });
            return;
        }

        List<Enquiry> all = store.getAll();
        List<MatchEntry> p1 = new ArrayList<MatchEntry>();
        List<MatchEntry> p2 = new ArrayList<MatchEntry>();
        for (int i = 0; i < all.size(); i++) {
            Enquiry e = all.get(i);
            if (matchesModelText(e.model, sel)) {
                MatchEntry me = new MatchEntry();
                me.localEnq = e;
                p1.add(me);
                continue;
            }
            String[] pm = findPrevMatch(e.prevModels, sel);
            if (pm != null) {
                MatchEntry me = new MatchEntry();
                me.localEnq = e;
                me.isSwitched = true;
                me.prevLabel = pm[0];
                me.prevDate = pm[1];
                p2.add(me);
                continue;
            }
            List<Enquiry.FollowUpLog> ls = store.getLogs(e.id);
            List<String> rms = new ArrayList<String>();
            for (int j = 0; j < ls.size(); j++) rms.add(ls.get(j).remark);
            String snip = findRemarkMention(e.remark, rms, sel);
            if (snip != null) {
                MatchEntry me = new MatchEntry();
                me.localEnq = e;
                me.isRemarkMention = true;
                me.remarkSnippet = snip;
                p2.add(me);
            }
        }

        host.addView(sectionHeader(act, p, "Current Enquiries (" + p1.size() + ")",
                true, true, null), UiKit.fullWidthLp(act, 8));
        if (p1.isEmpty()) {
            host.addView(simpleNotice(act, p, "No active enquiries",
                    "No customer currently enquired for " + sel.label + "."),
                    UiKit.fullWidthLp(act, 12));
        } else {
            for (int i = 0; i < p1.size(); i++) {
                host.addView(buildLocalMatchCard(act, p, store, catalog,
                        localVehs, sel, p1.get(i), false, onChanged),
                        UiKit.fullWidthLp(act, 10));
            }
        }

        if (!p2.isEmpty()) {
            View div = new View(act);
            div.setBackgroundColor(p.border);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 1));
            dlp.topMargin = UiKit.dp(act, 8);
            dlp.bottomMargin = UiKit.dp(act, 12);
            host.addView(div, dlp);

            host.addView(sectionHeader(act, p,
                    "Previously Enquired \u2022 Switched (" + p2.size() + ")",
                    false, p2Expanded, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            p2Expanded = !p2Expanded;
                            if (onChanged != null) onChanged.run();
                        }
                    }), UiKit.fullWidthLp(act, 8));
            if (p2Expanded) {
                for (int i = 0; i < p2.size(); i++) {
                    host.addView(buildLocalMatchCard(act, p, store, catalog,
                            localVehs, sel, p2.get(i), true, onChanged),
                            UiKit.fullWidthLp(act, 10));
                }
            }
        }
    }

    public static void renderTeamLookup(
            final Activity act, final ThemeEngine.Palette p,
            final TeamAdminSync.TeamSnapshot snap,
            final CatalogStore localCatalog,
            final String selectedLabel,
            final LinearLayout host,
            final PickCb onChangeVeh,
            final View.OnClickListener onClear,
            final TeamCardCb cardCb,
            final Runnable onToggleExpand) {
        final List<LookupVehicle> list = buildTeamVehicleList(snap, localCatalog);
        final LookupVehicle sel = findByLabel(list, selectedLabel);
        if (sel == null) {
            host.addView(simpleNotice(act, p, "Vehicle not found",
                    "Tap Vehicle Lookup again to pick a vehicle."));
            return;
        }
        host.addView(buildBanner(act, p, sel, false, true,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showPickerDialog(act, p, list, onChangeVeh);
                    }
                },
                onClear, null, null), UiKit.fullWidthLp(act, 12));
        renderTeamResults(act, p, snap, list, sel, host, cardCb, onToggleExpand);
    }

    private static void renderTeamResults(
            final Activity act, final ThemeEngine.Palette p,
            final TeamAdminSync.TeamSnapshot snap,
            final List<LookupVehicle> vehList,
            final LookupVehicle sel,
            final LinearLayout host,
            final TeamCardCb cardCb,
            final Runnable onRefresh) {
        Map<String, List<String>> logMap = buildTeamLogMap(snap);
        List<MatchEntry> p1 = new ArrayList<MatchEntry>();
        List<MatchEntry> p2 = new ArrayList<MatchEntry>();
        for (int i = 0; i < snap.enquiries.size(); i++) {
            TeamAdminSync.TeamEnquiry e = snap.enquiries.get(i);
            if (matchesModelText(e.model, sel)) {
                MatchEntry me = new MatchEntry();
                me.teamEnq = e;
                p1.add(me);
                continue;
            }
            String[] pm = findPrevMatch(e.prevModels, sel);
            if (pm != null) {
                MatchEntry me = new MatchEntry();
                me.teamEnq = e;
                me.isSwitched = true;
                me.prevLabel = pm[0];
                me.prevDate = pm[1];
                p2.add(me);
                continue;
            }
            String snip = findRemarkMention(e.remark, logMap.get(e.syncUid), sel);
            if (snip != null) {
                MatchEntry me = new MatchEntry();
                me.teamEnq = e;
                me.isRemarkMention = true;
                me.remarkSnippet = snip;
                p2.add(me);
            }
        }

        host.addView(sectionHeader(act, p,
                "Current Enquiries (" + p1.size() + ")",
                true, true, null), UiKit.fullWidthLp(act, 8));
        if (p1.isEmpty()) {
            host.addView(simpleNotice(act, p, "No active enquiries",
                    "No team customer is currently enquiring for " + sel.label + "."),
                    UiKit.fullWidthLp(act, 12));
        } else {
            for (int i = 0; i < p1.size(); i++) {
                host.addView(buildTeamMatchCard(act, p, snap, vehList,
                        sel, p1.get(i), false, cardCb),
                        UiKit.fullWidthLp(act, 10));
            }
        }

        if (!p2.isEmpty()) {
            View div = new View(act);
            div.setBackgroundColor(p.border);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 1));
            dlp.topMargin = UiKit.dp(act, 8);
            dlp.bottomMargin = UiKit.dp(act, 12);
            host.addView(div, dlp);

            host.addView(sectionHeader(act, p,
                    "Previously Enquired \u2022 Switched (" + p2.size() + ")",
                    false, teamP2Expanded, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            teamP2Expanded = !teamP2Expanded;
                            if (onRefresh != null) onRefresh.run();
                        }
                    }), UiKit.fullWidthLp(act, 8));
            if (teamP2Expanded) {
                for (int i = 0; i < p2.size(); i++) {
                    host.addView(buildTeamMatchCard(act, p, snap, vehList,
                            sel, p2.get(i), true, cardCb),
                            UiKit.fullWidthLp(act, 10));
                }
            }
        }
    }

    private static LinearLayout buildBanner(
            final Activity act, final ThemeEngine.Palette p,
            final LookupVehicle sel, boolean showModeSwitch, boolean teamMode,
            View.OnClickListener onChange, View.OnClickListener onClear,
            final Runnable onToggleMode, final Runnable onManagePhotos) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 12),
                UiKit.dp(act, 12), UiKit.dp(act, 12));
        int bg = Color.argb(p.isLight ? 18 : 34,
                Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent));
        card.setBackground(UiKit.roundedRect(bg, p.accent,
                UiKit.dp(act, 1), UiKit.dp(act, 14)));

        LinearLayout top = new LinearLayout(act);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        View thumb = VehiclePhotoHelper.buildThumbView(
                act, p, sel.photoFront, 50, 10,
                VehiclePhotoHelper.photoCount(
                        sel.photoFront, sel.photoSide, sel.photoBack),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        VehiclePhotoHelper.showGalleryViewer(
                                act, p, sel.label,
                                sel.photoFront, sel.photoSide, sel.photoBack,
                                0, onManagePhotos);
                    }
                });
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                UiKit.dp(act, 50), UiKit.dp(act, 50));
        tLp.rightMargin = UiKit.dp(act, 10);
        top.addView(thumb, tLp);

        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView lbl = new TextView(act);
        lbl.setText(teamMode ? "VEHICLE LOOKUP \u2022 TEAM" : "VEHICLE LOOKUP");
        lbl.setTextColor(p.accent);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setLetterSpacing(0.08f);
        col.addView(lbl);

        TextView name = new TextView(act);
        name.setText(sel.label);
        name.setTextColor(p.text);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        col.addView(name);
        top.addView(col, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnX = new TextView(act);
        btnX.setText("\u2715");
        btnX.setTextColor(p.text);
        btnX.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        btnX.setTypeface(Typeface.DEFAULT_BOLD);
        btnX.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 6),
                UiKit.dp(act, 10), UiKit.dp(act, 6));
        btnX.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 999)));
        btnX.setOnClickListener(onClear);
        top.addView(btnX);
        card.addView(top);

        HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout actions = new LinearLayout(act);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        TextView ch = smallPill(act, "Change Vehicle", p.card, p.accent, p.accent, onChange);
        actions.addView(ch, pillGap(act));
        if (showModeSwitch && onToggleMode != null) {
            actions.addView(smallPill(act,
                    teamMode ? "All Team \u2713" : "View All Team",
                    teamMode ? p.accent : p.card,
                    teamMode ? EnquiryViews.onAccentColor(p.accent) : p.text,
                    teamMode ? 0 : p.border,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { onToggleMode.run(); }
                    }), pillGap(act));
        }
        hs.addView(actions);
        LinearLayout.LayoutParams hLp = UiKit.fullWidthLp(act, 0);
        hLp.topMargin = UiKit.dp(act, 8);
        card.addView(hs, hLp);
        return card;
    }

    private static LinearLayout buildLocalMatchCard(
            final Activity act, final ThemeEngine.Palette p,
            final EnquiryStore store, final CatalogStore catalog,
            final List<LookupVehicle> vehList, final LookupVehicle sel,
            final MatchEntry me, boolean isPriority2,
            final Runnable onChanged) {
        final Enquiry e = me.localEnq;
        LookupVehicle dispVeh = isPriority2
                ? findVehicleForEnqModel(vehList, e.model) : sel;
        if (dispVeh == null) dispVeh = sel;
        final LookupVehicle imgVeh = dispVeh;

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 12),
                UiKit.dp(act, 12), UiKit.dp(act, 12));
        int bg = isPriority2 ? p.inputBg : p.card;
        int bd = isPriority2 ? p.border : p.accent;
        card.setBackground(UiKit.roundedRect(bg, bd, UiKit.dp(act, 1), UiKit.dp(act, 14)));

        if (isPriority2) {
            card.addView(buildTransitionBadge(act, p, me, e.model),
                    UiKit.fullWidthLp(act, 8));
        }

        LinearLayout top = new LinearLayout(act);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        View th = VehiclePhotoHelper.buildThumbView(act, p, imgVeh.photoFront,
                44, 10, VehiclePhotoHelper.photoCount(
                        imgVeh.photoFront, imgVeh.photoSide, imgVeh.photoBack),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        VehiclePhotoHelper.showGalleryViewer(act, p, imgVeh.label,
                                imgVeh.photoFront, imgVeh.photoSide, imgVeh.photoBack,
                                0, imgVeh.localId > 0 ? new Runnable() {
                                    @Override public void run() {
                                        VehiclePhotoHelper.showPhotoManagerDialog(
                                                act, catalog, imgVeh.localId, onChanged);
                                    }
                                } : null);
                    }
                });
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                UiKit.dp(act, 44), UiKit.dp(act, 44));
        tLp.rightMargin = UiKit.dp(act, 10);
        top.addView(th, tLp);

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView tvC = new TextView(act);
        tvC.setText(e.code + (e.city.isEmpty() ? "" : " \u2022 " + e.city));
        tvC.setTextColor(p.accent);
        tvC.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvC.setTypeface(Typeface.DEFAULT_BOLD);
        info.addView(tvC);

        TextView tvN = new TextView(act);
        tvN.setText(e.name);
        tvN.setTextColor(p.text);
        tvN.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        tvN.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvN.setSingleLine(true);
        tvN.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(tvN);

        TextView tvM = new TextView(act);
        tvM.setText(e.model + (e.phone.isEmpty() ? "" : " \u2022 " + e.phone));
        tvM.setTextColor(p.subtext);
        tvM.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        info.addView(tvM);
        top.addView(info, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView stBadge = stageBadge(act, p, e.status);
        top.addView(stBadge);
        card.addView(top, UiKit.fullWidthLp(act, 8));

        String meta = EnquiryDialogs.fmtStageAct(e.status, e.subStatus, e.currentActivity);
        String remText = (me.isRemarkMention && !me.remarkSnippet.isEmpty())
                ? "Match: \"" + me.remarkSnippet + "\""
                : (e.remark.isEmpty() ? "No remark added yet." : e.remark);
        TextView tvSub = new TextView(act);
        tvSub.setText(meta + "  \u2022  Next: "
                + EnquiryStore.formatDate(e.nextFollowUpDate) + "\n" + remText);
        tvSub.setTextColor(p.text);
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        tvSub.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 7),
                UiKit.dp(act, 10), UiKit.dp(act, 7));
        tvSub.setBackground(UiKit.roundedRect(p.bg, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 10)));
        card.addView(tvSub, UiKit.fullWidthLp(act, 8));

        HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout acts = new LinearLayout(act);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        acts.addView(smallPill(act, "Log Update", p.accent,
                EnquiryViews.onAccentColor(p.accent), 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.showQuickLogDialog(act, store, e, onChanged);
                    }
                }), pillGap(act));
        acts.addView(smallPill(act, "Call", p.card, p.text, p.border,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.dialPhone(act, e.phone);
                    }
                }), pillGap(act));
        acts.addView(smallPill(act, "WhatsApp",
                EnquiryDialogs.waBg(p), EnquiryDialogs.waFg(p), 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.openWhatsApp(act, e.phone,
                                "Hello " + e.name + ", regarding " + e.model + ".");
                    }
                }), pillGap(act));
        acts.addView(smallPill(act, "Edit", p.card, p.text, p.border,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.showEnquiryDialog(act, store, catalog, e, onChanged);
                    }
                }));
        hs.addView(acts);
        card.addView(hs);
        return card;
    }

    private static LinearLayout buildTeamMatchCard(
            final Activity act, final ThemeEngine.Palette p,
            final TeamAdminSync.TeamSnapshot snap,
            final List<LookupVehicle> vehList,
            final LookupVehicle sel,
            final MatchEntry me, boolean isPriority2,
            final TeamCardCb cardCb) {
        final TeamAdminSync.TeamEnquiry e = me.teamEnq;
        TeamAdminSync.TeamUser ow = findUser(snap, e.ownerKey);
        String owName = ow != null ? ow.name : "Sales Member";
        String owAvatar = ow != null ? ow.avatarB64 : "";

        LookupVehicle dispVeh = isPriority2
                ? findVehicleForEnqModel(vehList, e.model) : sel;
        if (dispVeh == null) dispVeh = sel;
        final LookupVehicle imgVeh = dispVeh;

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 12),
                UiKit.dp(act, 12), UiKit.dp(act, 12));
        int bg = isPriority2 ? p.inputBg : p.card;
        int bd = isPriority2 ? p.border : p.accent;
        card.setBackground(UiKit.roundedRect(bg, bd, UiKit.dp(act, 1), UiKit.dp(act, 14)));

        LinearLayout owRow = new LinearLayout(act);
        owRow.setOrientation(LinearLayout.HORIZONTAL);
        owRow.setGravity(Gravity.CENTER_VERTICAL);
        owRow.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 5),
                UiKit.dp(act, 10), UiKit.dp(act, 5));
        int owBg = Color.argb(p.isLight ? 18 : 34,
                Color.red(p.accent), Color.green(p.accent), Color.blue(p.accent));
        owRow.setBackground(UiKit.roundedRect(owBg, 0, 0, UiKit.dp(act, 999)));

        View dp = AvatarHelper.buildAvatarView(
                act, p, e.ownerKey, owName, owAvatar, 24);
        LinearLayout.LayoutParams dpLp = new LinearLayout.LayoutParams(
                UiKit.dp(act, 24), UiKit.dp(act, 24));
        dpLp.rightMargin = UiKit.dp(act, 7);
        owRow.addView(dp, dpLp);

        TextView tvOw = new TextView(act);
        tvOw.setText("Handled by " + owName + " \u2022 " + e.code);
        tvOw.setTextColor(p.accent);
        tvOw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
        tvOw.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvOw.setSingleLine(true);
        tvOw.setEllipsize(TextUtils.TruncateAt.END);
        owRow.addView(tvOw, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(owRow, UiKit.fullWidthLp(act, 8));

        if (isPriority2) {
            card.addView(buildTransitionBadge(act, p, me, e.model),
                    UiKit.fullWidthLp(act, 8));
        }

        LinearLayout top = new LinearLayout(act);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        View th = VehiclePhotoHelper.buildThumbView(act, p, imgVeh.photoFront,
                44, 10, VehiclePhotoHelper.photoCount(
                        imgVeh.photoFront, imgVeh.photoSide, imgVeh.photoBack),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        VehiclePhotoHelper.showGalleryViewer(act, p, imgVeh.label,
                                imgVeh.photoFront, imgVeh.photoSide, imgVeh.photoBack,
                                0, null);
                    }
                });
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                UiKit.dp(act, 44), UiKit.dp(act, 44));
        tLp.rightMargin = UiKit.dp(act, 10);
        top.addView(th, tLp);

        LinearLayout info = new LinearLayout(act);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView tvN = new TextView(act);
        tvN.setText(e.name + (e.city.isEmpty() ? "" : " \u2022 " + e.city));
        tvN.setTextColor(p.text);
        tvN.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.8f);
        tvN.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tvN.setSingleLine(true);
        tvN.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(tvN);

        TextView tvM = new TextView(act);
        tvM.setText(e.model + (e.phone.isEmpty() ? "" : " \u2022 " + e.phone));
        tvM.setTextColor(p.subtext);
        tvM.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        info.addView(tvM);
        top.addView(info, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        top.addView(stageBadge(act, p, e.status));
        card.addView(top, UiKit.fullWidthLp(act, 8));

        String meta = EnquiryDialogs.fmtStageAct(e.status, e.subStatus, e.currentActivity);
        String remText = (me.isRemarkMention && !me.remarkSnippet.isEmpty())
                ? "Match: \"" + me.remarkSnippet + "\""
                : (e.remark.isEmpty() ? "No remark yet." : e.remark);
        TextView tvSub = new TextView(act);
        tvSub.setText(meta + "  \u2022  Next: "
                + EnquiryStore.formatDate(e.nextFollowUpDate) + "\n" + remText);
        tvSub.setTextColor(p.text);
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        tvSub.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 7),
                UiKit.dp(act, 10), UiKit.dp(act, 7));
        tvSub.setBackground(UiKit.roundedRect(p.bg, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 10)));
        card.addView(tvSub, UiKit.fullWidthLp(act, 8));

        HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout acts = new LinearLayout(act);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        if (cardCb != null) {
            acts.addView(smallPill(act, "Log Update", p.accent,
                    EnquiryViews.onAccentColor(p.accent), 0,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { cardCb.onLog(e); }
                    }), pillGap(act));
            acts.addView(smallPill(act, "Allot", p.card, p.accent, p.accent,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { cardCb.onAllot(e); }
                    }), pillGap(act));
        }
        acts.addView(smallPill(act, "Call", p.card, p.text, p.border,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.dialPhone(act, e.phone);
                    }
                }), pillGap(act));
        acts.addView(smallPill(act, "WhatsApp",
                EnquiryDialogs.waBg(p), EnquiryDialogs.waFg(p), 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        EnquiryDialogs.openWhatsApp(act, e.phone,
                                "Hello " + e.name + ", re: " + e.model + ".");
                    }
                }), pillGap(act));
        if (cardCb != null) {
            acts.addView(smallPill(act, "PDF", p.card, p.accent, p.border,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { cardCb.onPdf(e); }
                    }), pillGap(act));
            acts.addView(smallPill(act, "Edit", p.card, p.text, p.border,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { cardCb.onEdit(e); }
                    }));
        }
        hs.addView(acts);
        card.addView(hs);
        return card;
    }

    private static TextView buildTransitionBadge(
            Activity act, ThemeEngine.Palette p, MatchEntry me, String currentModel) {
        TextView tv = new TextView(act);
        int amber = Color.parseColor(p.isLight ? "#B45309" : "#FBBF24");
        int bg = Color.argb(p.isLight ? 26 : 40,
                Color.red(amber), Color.green(amber), Color.blue(amber));
        if (me.isSwitched) {
            String dt = me.prevDate.isEmpty()
                    ? "" : " (" + EnquiryStore.formatDate(me.prevDate) + ")";
            tv.setText("\u21BA  " + me.prevLabel + "  \u2192  " + currentModel + dt);
        } else {
            tv.setText("Mentioned in remark  \u2022  Now: " + currentModel);
        }
        tv.setTextColor(amber);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.8f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(UiKit.dp(act, 9), UiKit.dp(act, 5),
                UiKit.dp(act, 9), UiKit.dp(act, 5));
        tv.setBackground(UiKit.roundedRect(bg, amber, UiKit.dp(act, 1), UiKit.dp(act, 8)));
        return tv;
    }

    private static LinearLayout sectionHeader(
            Activity act, ThemeEngine.Palette p, String title,
            boolean primary, boolean expanded, View.OnClickListener toggle) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiKit.dp(act, 4), UiKit.dp(act, 4),
                UiKit.dp(act, 4), UiKit.dp(act, 2));

        TextView dot = new TextView(act);
        dot.setText(primary ? "\u25CF" : "\u25CB");
        dot.setTextColor(primary ? p.accent : p.subtext);
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.rightMargin = UiKit.dp(act, 6);
        row.addView(dot, dlp);

        TextView tv = new TextView(act);
        tv.setText(title);
        tv.setTextColor(primary ? p.text : p.subtext);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        row.addView(tv, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (toggle != null) {
            TextView ar = new TextView(act);
            ar.setText(expanded ? "Hide \u25B2" : "Show \u25BC");
            ar.setTextColor(p.accent);
            ar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
            ar.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(ar);
            row.setOnClickListener(toggle);
        }
        return row;
    }

    private static LinearLayout simpleNotice(
            Activity act, ThemeEngine.Palette p, String title, String desc) {
        LinearLayout c = new LinearLayout(act);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(UiKit.dp(act, 14), UiKit.dp(act, 12),
                UiKit.dp(act, 14), UiKit.dp(act, 12));
        c.setBackground(UiKit.roundedRect(p.card, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 12)));
        TextView t = new TextView(act);
        t.setText(title);
        t.setTextColor(p.text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        TextView d = new TextView(act);
        d.setText(desc);
        d.setTextColor(p.subtext);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        c.addView(t);
        c.addView(d);
        return c;
    }

    private static TextView stageBadge(Activity act, ThemeEngine.Palette p, String st) {
        int a = p.isLight ? 32 : 48;
        int fg = p.subtext;
        if ("Hot".equalsIgnoreCase(st)) fg = Color.parseColor(p.isLight ? "#DC2626" : "#FB7185");
        else if ("Warm".equalsIgnoreCase(st)) fg = Color.parseColor(p.isLight ? "#D97706" : "#FBBF24");
        else if ("Booked".equalsIgnoreCase(st) || "Delivered".equalsIgnoreCase(st)) fg = p.ok;
        else if ("Cold".equalsIgnoreCase(st)) fg = p.accent;
        int bg = Color.argb(a, Color.red(fg), Color.green(fg), Color.blue(fg));
        TextView tv = new TextView(act);
        tv.setText(st);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 3),
                UiKit.dp(act, 8), UiKit.dp(act, 3));
        tv.setBackground(UiKit.roundedRect(bg, 0, 0, UiKit.dp(act, 999)));
        return tv;
    }

    private static TextView smallPill(
            Activity act, String txt, int bg, int fg, int stroke,
            View.OnClickListener click) {
        TextView tv = new TextView(act);
        tv.setText(txt);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.4f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(UiKit.dp(act, 11), UiKit.dp(act, 6),
                UiKit.dp(act, 11), UiKit.dp(act, 6));
        tv.setBackground(UiKit.roundedRect(bg, stroke,
                stroke == 0 ? 0 : UiKit.dp(act, 1), UiKit.dp(act, 999)));
        tv.setOnClickListener(click);
        return tv;
    }

    private static LinearLayout.LayoutParams pillGap(Activity act) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = UiKit.dp(act, 6);
        return lp;
    }

    public static TeamAdminSync.TeamUser findUser(
            TeamAdminSync.TeamSnapshot snap, String ownerKey) {
        if (snap == null || ownerKey == null) return null;
        for (int i = 0; i < snap.users.size(); i++) {
            if (ownerKey.equals(snap.users.get(i).ownerKey)) return snap.users.get(i);
        }
        return null;
    }

    private static boolean isDead(Activity act) {
        if (act == null || act.isFinishing()) return true;
        return android.os.Build.VERSION.SDK_INT >= 17 && act.isDestroyed();
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
