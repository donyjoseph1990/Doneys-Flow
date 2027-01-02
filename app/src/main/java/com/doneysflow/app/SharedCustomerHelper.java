package com.doneysflow.app;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class SharedCustomerHelper {
  public static final String SHARED_OWNER = "TEAM_SHARED";
  private static final String TBL = "shared_customers", PRIV_KEY = "__PRIVATE__";
  private static final String COLS = "sync_uid,name,phone,city,notes,created_at,updated_at,deleted,is_shared,created_by_name,allotted_to_key,allotted_to_name,allotted_by_name,allotted_at";
  private static long lastFetchMs = 0L; private static boolean fetching = false;
  public static class SharedCust {
    public String syncUid = "", name = "", phone = "", city = "", notes = "", createdAt = "";
    public String createdByName = "Admin", allottedToKey = "", allottedToName = "", allottedByName = "";
    public long updatedAt = 0L, allottedAt = 0L; public int deleted = 0;
  }
  static class Member { String key = "", name = "", phone = ""; }
  public interface NewEnqCb { void onNewEnquiry(SharedCust sc); }
  private static void ensureTable(SQLiteDatabase d) {
    d.execSQL("CREATE TABLE IF NOT EXISTS " + TBL + " (sync_uid TEXT PRIMARY KEY, name TEXT, phone TEXT, city TEXT, notes TEXT, created_at TEXT, updated_at INTEGER DEFAULT 0, deleted INTEGER DEFAULT 0, created_by_name TEXT, allotted_to_key TEXT, allotted_to_name TEXT, allotted_by_name TEXT, allotted_at INTEGER DEFAULT 0, dirty INTEGER DEFAULT 0)");
  }
  private static List<SharedCust> readLocal(UserDb db, String where) {
    List<SharedCust> out = new ArrayList<SharedCust>(); if (db == null) return out;
    SQLiteDatabase d = db.getWritableDatabase(); ensureTable(d);
    Cursor c = d.rawQuery("SELECT sync_uid,name,phone,city,notes,created_at,updated_at,deleted,created_by_name,allotted_to_key,allotted_to_name,allotted_by_name,allotted_at FROM " + TBL + " " + where + " ORDER BY updated_at DESC", null);
    try {
      while (c.moveToNext()) {
        SharedCust s = new SharedCust();
        s.syncUid = safe(c.getString(0)); s.name = safe(c.getString(1)); s.phone = safe(c.getString(2));
        s.city = safe(c.getString(3)); s.notes = safe(c.getString(4)); s.createdAt = safe(c.getString(5));
        s.updatedAt = c.getLong(6); s.deleted = c.getInt(7); s.createdByName = safeOr(c.getString(8), "Admin");
        s.allottedToKey = safe(c.getString(9)); s.allottedToName = safe(c.getString(10));
        s.allottedByName = safe(c.getString(11)); s.allottedAt = c.getLong(12); out.add(s);
      }
    } finally { c.close(); }
    return out;
  }
  private static void upsertLocal(SQLiteDatabase d, SharedCust s, int dirty) {
    ensureTable(d); ContentValues cv = new ContentValues();
    cv.put("sync_uid", s.syncUid); cv.put("name", s.name); cv.put("phone", s.phone); cv.put("city", s.city);
    cv.put("notes", s.notes); cv.put("created_at", s.createdAt); cv.put("updated_at", s.updatedAt);
    cv.put("deleted", s.deleted); cv.put("created_by_name", s.createdByName); cv.put("allotted_to_key", s.allottedToKey);
    cv.put("allotted_to_name", s.allottedToName); cv.put("allotted_by_name", s.allottedByName);
    cv.put("allotted_at", s.allottedAt); cv.put("dirty", dirty);
    d.insertWithOnConflict(TBL, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
  }
  public static void openAdd(Activity act, UserDb db, CatalogStore catalog, Runnable onChanged) {
    if (db != null && TeamAdminSync.isAdmin(act, db)) showFormDialog(act, db, catalog, null, onChanged);
    else CatalogViews.showCustomerDialog(act, catalog, null, onChanged);
  }
  public static void renderSection(final Activity act, final UserDb db, final CatalogStore catalog,
      LinearLayout host, NewEnqCb enqCb, final Runnable onChanged) {
    if (db == null || host == null) return;
    ThemeEngine.Palette p = ThemeEngine.current(act);
    boolean isAdmin = TeamAdminSync.isAdmin(act, db);
    List<SharedCust> list = filterVisible(act, db, readLocal(db, "WHERE COALESCE(deleted,0)=0"), isAdmin);
    fetchIfStale(act, db, false, onChanged);
    LinearLayout hdr = new LinearLayout(act); hdr.setOrientation(LinearLayout.HORIZONTAL); hdr.setGravity(Gravity.CENTER_VERTICAL);
    TextView t = new TextView(act); t.setText((isAdmin ? "Team Shared Customers" : "Allotted Customers") + " (" + list.size() + ")");
    t.setTextColor(p.accent); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f);
    t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    hdr.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    hdr.addView(pill(act, "\u21BB Refresh", p.inputBg, p.accent, p.border, new View.OnClickListener() {
      @Override public void onClick(View v) { fetchIfStale(act, db, true, onChanged); }
    }));
    host.addView(hdr, UiKit.fullWidthLp(act, 8));
    if (list.isEmpty()) {
      TextView em = new TextView(act); em.setText(isAdmin ? "No shared customers yet." : "No customers allotted to you yet.");
      em.setTextColor(p.muted); em.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
      host.addView(em, UiKit.fullWidthLp(act, 8));
    } else {
      for (int i = 0; i < list.size(); i++) host.addView(buildCard(act, db, catalog, p, list.get(i), isAdmin, enqCb, onChanged), UiKit.fullWidthLp(act, 8));
    }
  }
  private static LinearLayout buildCard(final Activity act, final UserDb db, final CatalogStore catalog,
      ThemeEngine.Palette p, final SharedCust sc, boolean isAdmin, final NewEnqCb enqCb, final Runnable onChanged) {
    String myKey = safe(db.getOwnerKey()); boolean forMe = !myKey.isEmpty() && myKey.equals(sc.allottedToKey);
    boolean allotted = !sc.allottedToName.isEmpty();
    LinearLayout card = new LinearLayout(act); card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 11), UiKit.dp(act, 12), UiKit.dp(act, 11));
    card.setBackground(UiKit.roundedRect(p.card, forMe ? p.accent : p.border, UiKit.dp(act, 1), UiKit.dp(act, 13)));
    int bCol = allotted ? Color.parseColor(p.isLight ? "#B45309" : "#FBBF24") : p.accent;
    TextView bd = new TextView(act); bd.setText(allotted ? "Allotted to " + sc.allottedToName : "Shared by " + sc.createdByName);
    bd.setTextColor(bCol); bd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f); bd.setTypeface(Typeface.DEFAULT_BOLD);
    bd.setPadding(UiKit.dp(act, 8), UiKit.dp(act, 3), UiKit.dp(act, 8), UiKit.dp(act, 3));
    bd.setBackground(UiKit.roundedRect(Color.argb(p.isLight ? 26 : 42, Color.red(bCol), Color.green(bCol), Color.blue(bCol)), bCol, UiKit.dp(act, 1), UiKit.dp(act, 999)));
    LinearLayout bRow = new LinearLayout(act); bRow.addView(bd); card.addView(bRow, UiKit.fullWidthLp(act, 6));
    TextView nm = new TextView(act); nm.setText(sc.name); nm.setTextColor(p.text); nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
    nm.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD)); card.addView(nm);
    TextView sub = new TextView(act); sub.setText(sc.phone + (sc.city.isEmpty() ? "" : " \u2022 " + sc.city));
    sub.setTextColor(p.subtext); sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f); card.addView(sub, UiKit.fullWidthLp(act, 4));
    if (!sc.notes.isEmpty()) {
      TextView nt = new TextView(act); nt.setText(sc.notes); nt.setTextColor(p.muted);
      nt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.4f); card.addView(nt, UiKit.fullWidthLp(act, 4));
    }
    if (allotted && !sc.allottedByName.isEmpty()) {
      TextView ab = new TextView(act); ab.setText("Shared by " + sc.createdByName + " \u2022 Allotted by " + sc.allottedByName);
      ab.setTextColor(p.muted); ab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f); card.addView(ab, UiKit.fullWidthLp(act, 6));
    }
    addActions(act, db, catalog, p, card, sc, isAdmin, allotted, enqCb, onChanged); return card;
  }
  private static void addActions(final Activity act, final UserDb db, final CatalogStore catalog,
      ThemeEngine.Palette p, LinearLayout card, final SharedCust sc, boolean isAdmin,
      boolean allotted, final NewEnqCb enqCb, final Runnable onChanged) {
    HorizontalScrollView hs = new HorizontalScrollView(act); hs.setHorizontalScrollBarEnabled(false);
    LinearLayout row = new LinearLayout(act); row.setOrientation(LinearLayout.HORIZONTAL);
    row.addView(pill(act, "Call", p.inputBg, p.text, p.border, new View.OnClickListener() {
      @Override public void onClick(View v) { EnquiryDialogs.dialPhone(act, sc.phone); }
    }), gap(act));
    row.addView(pill(act, "WhatsApp", EnquiryDialogs.waBg(p), EnquiryDialogs.waFg(p), 0, new View.OnClickListener() {
      @Override public void onClick(View v) { EnquiryDialogs.openWhatsApp(act, sc.phone, "Hello " + sc.name + ","); }
    }), gap(act));
    row.addView(pill(act, "+ Enquiry", p.accent, EnquiryViews.onAccentColor(p.accent), 0, new View.OnClickListener() {
      @Override public void onClick(View v) { if (enqCb != null) enqCb.onNewEnquiry(sc); }
    }), gap(act));
    if (isAdmin) {
      row.addView(pill(act, allotted ? "Re-Allot" : "Allot", p.inputBg, p.accent, p.accent, new View.OnClickListener() {
        @Override public void onClick(View v) { showAllotDialog(act, db, sc, onChanged); }
      }), gap(act));
      row.addView(pill(act, "Edit", p.inputBg, p.text, p.border, new View.OnClickListener() {
        @Override public void onClick(View v) { showFormDialog(act, db, catalog, sc, onChanged); }
      }), gap(act));
      row.addView(pill(act, "Delete", Color.argb(p.isLight ? 24 : 42, Color.red(p.err), Color.green(p.err), Color.blue(p.err)), p.err, 0, new View.OnClickListener() {
        @Override public void onClick(View v) { showDeleteDialog(act, db, sc, onChanged); }
      }));
    }
    hs.addView(row); card.addView(hs, UiKit.fullWidthLp(act, 0));
  }
  public static void showFormDialog(final Activity act, final UserDb db, final CatalogStore catalog,
      final SharedCust ex, final Runnable onChanged) {
    final ThemeEngine.Palette p = ThemeEngine.current(act);
    ScrollView sv = new ScrollView(act); LinearLayout f = new LinearLayout(act); f.setOrientation(LinearLayout.VERTICAL);
    f.setPadding(UiKit.dp(act, 18), UiKit.dp(act, 12), UiKit.dp(act, 18), UiKit.dp(act, 10)); sv.addView(f);
    final EditText etNm = UiKit.input(act, "Customer name", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
    final EditText etPh = UiKit.input(act, "Phone number", InputType.TYPE_CLASS_PHONE);
    final EditText etCt = UiKit.input(act, "City / Area", InputType.TYPE_CLASS_TEXT);
    final EditText etNt = UiKit.input(act, "Notes / details", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    if (ex != null) { etNm.setText(ex.name); etPh.setText(ex.phone); etCt.setText(ex.city); etNt.setText(ex.notes); }
    addField(act, f, "Customer Name *", etNm); addField(act, f, "Phone Number *", etPh);
    addField(act, f, "City", etCt); addField(act, f, "Notes", etNt);
    final List<String> keys = new ArrayList<String>(), labels = new ArrayList<String>(), names = new ArrayList<String>();
    keys.add(""); labels.add("Don't Allot (All Team)"); names.add("");
    if (ex == null) { keys.add(PRIV_KEY); labels.add("Private (Only Me)"); names.add(""); }
    else if (!ex.allottedToKey.isEmpty()) { keys.add(ex.allottedToKey); labels.add(ex.allottedToName + " (Current)"); names.add(ex.allottedToName); }
    final Spinner sp = new Spinner(act); sp.setBackground(UiKit.roundedRect(p.inputBg, p.border, UiKit.dp(act, 1), UiKit.dp(act, 10)));
    final ArrayAdapter<String> ad = makeAdapter(act, p, labels); sp.setAdapter(ad);
    if (ex != null && !ex.allottedToKey.isEmpty()) sp.setSelection(1);
    addField(act, f, "Allot to Team Member (Optional)", sp);
    final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p))
        .setTitle(ex == null ? "Add Customer" : "Edit Shared Customer").setView(sv)
        .setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
    bindFormSave(act, db, catalog, p, dlg, ex, etNm, etPh, etCt, etNt, sp, keys, names, onChanged);
    loadMembersToSpinner(act, db, keys, labels, names, ad); dlg.show();
  }
  private static void bindFormSave(final Activity act, final UserDb db, final CatalogStore catalog,
      final ThemeEngine.Palette p, final AlertDialog dlg, final SharedCust ex,
      final EditText etNm, final EditText etPh, final EditText etCt, final EditText etNt,
      final Spinner sp, final List<String> keys, final List<String> names, final Runnable onChanged) {
    dlg.setOnShowListener(new DialogInterface.OnShowListener() {
      @Override public void onShow(DialogInterface d) {
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
          @Override public void onClick(View v) {
            String nm = etNm.getText().toString().trim(), ph = etPh.getText().toString().trim();
            if (nm.isEmpty() || ph.isEmpty()) { Toast.makeText(act, "Name and phone required", Toast.LENGTH_SHORT).show(); return; }
            String ct = etCt.getText().toString().trim(), nt = etNt.getText().toString().trim();
            String np = normPhone(ph), exUid = ex == null ? "" : ex.syncUid;
            SharedCust sDup = findByPhone(db, np, exUid);
            if (sDup != null) { Toast.makeText(act, "Duplicate phone in Shared: " + sDup.name, Toast.LENGTH_LONG).show(); return; }
            if (ex == null && catalog != null) {
              CatalogStore.Customer cDup = catalog.findCustomerByPhone(np, -1L);
              if (cDup != null) { Toast.makeText(act, "Duplicate phone in My Customers: " + cDup.name, Toast.LENGTH_LONG).show(); return; }
            }
            int idx = Math.max(0, Math.min(sp.getSelectedItemPosition(), keys.size() - 1));
            String selK = keys.get(idx), selN = names.get(idx);
            if (PRIV_KEY.equals(selK) && catalog != null) {
              CatalogStore.Customer cu = new CatalogStore.Customer(); cu.name = nm; cu.phone = ph; cu.city = ct; cu.notes = nt;
              catalog.saveCustomer(cu); dlg.dismiss(); Toast.makeText(act, "Saved private customer", Toast.LENGTH_SHORT).show();
              if (onChanged != null) onChanged.run(); return;
            }
            saveSharedFromForm(act, db, ex, nm, ph, ct, nt, selK, selN, onChanged); dlg.dismiss();
          }
        });
      }
    });
  }
  private static void saveSharedFromForm(Activity act, UserDb db, SharedCust ex, String nm, String ph, String ct, String nt, String selK, String selN, Runnable onChanged) {
    long now = System.currentTimeMillis(); SharedCust s = ex != null ? ex : new SharedCust();
    if (s.syncUid.isEmpty()) { s.syncUid = UUID.randomUUID().toString(); s.createdAt = todayIso(); s.createdByName = actorName(act, db); }
    s.name = nm; s.phone = ph; s.city = ct; s.notes = nt; s.updatedAt = now; s.deleted = 0;
    if (selK.isEmpty()) { s.allottedToKey = ""; s.allottedToName = ""; s.allottedByName = ""; s.allottedAt = 0L; }
    else if (!selK.equals(s.allottedToKey)) { s.allottedToKey = selK; s.allottedToName = selN; s.allottedByName = actorName(act, db); s.allottedAt = now; }
    upsertLocal(db.getWritableDatabase(), s, 1); if (onChanged != null) onChanged.run();
    Toast.makeText(act, selK.isEmpty() ? "Shared with all team" : "Allotted to " + selN, Toast.LENGTH_SHORT).show();
    pushAsync(act, db, s, onChanged);
  }
  private static void showAllotDialog(final Activity act, final UserDb db, final SharedCust sc, final Runnable onChanged) {
    final ThemeEngine.Palette p = ThemeEngine.current(act);
    ScrollView sv = new ScrollView(act); final LinearLayout box = new LinearLayout(act); box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 10), UiKit.dp(act, 16), UiKit.dp(act, 10)); sv.addView(box);
    final AlertDialog dlg = new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p)).setTitle("Allot \u2022 " + sc.name).setView(sv).setNegativeButton("Cancel", null).create();
    box.addView(allotRow(act, p, "Don't Allot (All Team)", "Visible to everyone unallotted", sc.allottedToKey.isEmpty(), new View.OnClickListener() {
      @Override public void onClick(View v) { applyAllot(act, db, sc, "", "", onChanged); dlg.dismiss(); }
    }), UiKit.fullWidthLp(act, 8));
    final TextView st = new TextView(act); st.setText("Loading team members..."); st.setTextColor(p.muted); box.addView(st);
    new Thread(new Runnable() { @Override public void run() {
      final List<Member> ms = fetchMembers(act, db);
      new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() {
        if (dead(act)) return; box.removeView(st);
        if (ms.isEmpty()) { TextView em = new TextView(act); em.setText("No team members found."); em.setTextColor(p.muted); box.addView(em); return; }
        for (int i = 0; i < ms.size(); i++) {
          final Member m = ms.get(i);
          box.addView(allotRow(act, p, m.name, m.phone, m.key.equals(sc.allottedToKey), new View.OnClickListener() {
            @Override public void onClick(View v) { applyAllot(act, db, sc, m.key, m.name, onChanged); dlg.dismiss(); }
          }), UiKit.fullWidthLp(act, 8));
        }
      } });
    } }).start();
    dlg.show();
  }
  private static void applyAllot(Activity act, UserDb db, SharedCust sc, String key, String name, Runnable onChanged) {
    long now = System.currentTimeMillis(); sc.updatedAt = now;
    if (key.isEmpty()) { sc.allottedToKey = ""; sc.allottedToName = ""; sc.allottedByName = ""; sc.allottedAt = 0L; }
    else { sc.allottedToKey = key; sc.allottedToName = name; sc.allottedByName = actorName(act, db); sc.allottedAt = now; }
    upsertLocal(db.getWritableDatabase(), sc, 1); if (onChanged != null) onChanged.run();
    Toast.makeText(act, key.isEmpty() ? "Moved to All Team" : "Allotted to " + name, Toast.LENGTH_SHORT).show();
    pushAsync(act, db, sc, onChanged);
  }
  private static void showDeleteDialog(final Activity act, final UserDb db, final SharedCust sc, final Runnable onChanged) {
    ThemeEngine.Palette p = ThemeEngine.current(act);
    new AlertDialog.Builder(act, EnquiryDialogs.dialogTheme(p)).setTitle("Delete Shared Customer")
        .setMessage("Remove " + sc.name + " for all team members?").setNegativeButton("Cancel", null)
        .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
          @Override public void onClick(DialogInterface d, int w) {
            sc.deleted = 1; sc.updatedAt = System.currentTimeMillis();
            upsertLocal(db.getWritableDatabase(), sc, 1); if (onChanged != null) onChanged.run();
            pushAsync(act, db, sc, onChanged);
          }
        }).show();
  }
  private static void fetchIfStale(final Activity act, final UserDb db, final boolean force, final Runnable onChanged) {
    long now = System.currentTimeMillis(); if (fetching || (!force && now - lastFetchMs < 15000L)) return;
    fetching = true; lastFetchMs = now;
    new Thread(new Runnable() { @Override public void run() {
      boolean changed = false;
      try {
        flushDirty(db);
        String before = sigOf(readLocal(db, "WHERE COALESCE(deleted,0)=0"));
        String url = base() + "/rest/v1/df_customers?owner_key=eq." + SHARED_OWNER + "&deleted=eq.0&select=" + COLS + "&order=updated_at.desc&limit=500";
        JSONArray arr = new JSONArray(httpGet(url)); SQLiteDatabase d = db.getWritableDatabase(); ensureTable(d);
        d.beginTransaction();
        try {
          d.delete(TBL, "COALESCE(dirty,0)=0", null);
          for (int i = 0; i < arr.length(); i++) {
            SharedCust s = fromJson(arr.getJSONObject(i));
            if (s.syncUid.isEmpty()) continue;
            Cursor chk = d.rawQuery("SELECT dirty FROM " + TBL + " WHERE sync_uid=? LIMIT 1", new String[]{s.syncUid});
            boolean skip = false; try { if (chk.moveToFirst() && chk.getInt(0) == 1) skip = true; } finally { chk.close(); }
            if (!skip) upsertLocal(d, s, 0);
          }
          d.setTransactionSuccessful();
        } finally { d.endTransaction(); }
        changed = !before.equals(sigOf(readLocal(db, "WHERE COALESCE(deleted,0)=0")));
      } catch (Exception ignored) {} finally { fetching = false; }
      final boolean notify = changed || force;
      if (notify) new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() {
        if (!dead(act) && onChanged != null) onChanged.run();
      } });
    } }).start();
  }
  private static void pushAsync(final Activity act, final UserDb db, final SharedCust sc, Runnable onChanged) {
    new Thread(new Runnable() { @Override public void run() {
      boolean ok = false;
      try {
        httpUpsert("df_customers", "sync_uid", new JSONArray().put(toJson(sc)));
        db.getWritableDatabase().execSQL("UPDATE " + TBL + " SET dirty=0 WHERE sync_uid=? AND updated_at=?", new Object[]{sc.syncUid, sc.updatedAt});
        ok = true;
      } catch (Exception ignored) {}
      if (!ok) new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() {
        if (!dead(act)) Toast.makeText(act, "Saved locally (will sync when online)", Toast.LENGTH_SHORT).show();
      } });
    } }).start();
  }
  private static void flushDirty(UserDb db) throws Exception {
    List<SharedCust> dirty = readLocal(db, "WHERE COALESCE(dirty,0)=1"); if (dirty.isEmpty()) return;
    JSONArray arr = new JSONArray(); for (int i = 0; i < dirty.size(); i++) arr.put(toJson(dirty.get(i)));
    httpUpsert("df_customers", "sync_uid", arr);
    SQLiteDatabase d = db.getWritableDatabase();
    for (int i = 0; i < dirty.size(); i++) d.execSQL("UPDATE " + TBL + " SET dirty=0 WHERE sync_uid=? AND updated_at=?", new Object[]{dirty.get(i).syncUid, dirty.get(i).updatedAt});
  }
  private static List<Member> fetchMembers(Context ctx, UserDb db) {
    List<Member> out = new ArrayList<Member>(); HashSet<String> sup = new HashSet<String>();
    boolean viewerSup = TeamAdminSync.isSuperAdmin(ctx, db);
    if (!viewerSup) try {
      JSONArray a = new JSONArray(httpGet(base() + "/rest/v1/df_admins?select=*&limit=50"));
      for (int i = 0; i < a.length(); i++) {
        JSONObject r = a.getJSONObject(i); String sv = String.valueOf(r.opt("is_super"));
        if ("true".equalsIgnoreCase(sv) || "1".equals(sv)) sup.add(safe(r.optString("owner_key", r.optString("id", ""))));
      }
    } catch (Exception ignored) {}
    try {
      JSONArray arr = new JSONArray(httpGet(base() + "/rest/v1/df_users?select=*&limit=200"));
      for (int i = 0; i < arr.length(); i++) {
        JSONObject r = arr.getJSONObject(i); String k = safe(r.optString("owner_key", ""));
        if (k.isEmpty() || SHARED_OWNER.equals(k) || (!viewerSup && sup.contains(k))) continue;
        if (!r.isNull("is_active")) { String ia = String.valueOf(r.opt("is_active")); if ("false".equalsIgnoreCase(ia) || "0".equals(ia)) continue; }
        Member m = new Member(); m.key = k; m.name = safeOr(r.optString("name", ""), "Team Member"); m.phone = safe(r.optString("phone", "")); out.add(m);
      }
    } catch (Exception ignored) {}
    return out;
  }
  private static void loadMembersToSpinner(final Activity act, final UserDb db, final List<String> keys,
      final List<String> labels, final List<String> names, final ArrayAdapter<String> ad) {
    new Thread(new Runnable() { @Override public void run() {
      final List<Member> ms = fetchMembers(act, db);
      new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() {
        if (dead(act)) return;
        for (int i = 0; i < ms.size(); i++) {
          Member m = ms.get(i); if (keys.contains(m.key)) continue;
          keys.add(m.key); labels.add(m.name + (m.phone.isEmpty() ? "" : " (" + m.phone + ")")); names.add(m.name);
        }
        ad.notifyDataSetChanged();
      } });
    } }).start();
  }
  private static JSONObject toJson(SharedCust s) throws Exception {
    JSONObject o = new JSONObject();
    o.put("sync_uid", s.syncUid); o.put("owner_key", SHARED_OWNER); o.put("name", s.name); o.put("phone", s.phone);
    o.put("city", s.city); o.put("notes", s.notes); o.put("is_favorite", 0); o.put("created_at", s.createdAt);
    o.put("updated_at", s.updatedAt); o.put("deleted", s.deleted); o.put("is_shared", 1);
    o.put("created_by_name", s.createdByName); o.put("allotted_to_key", s.allottedToKey);
    o.put("allotted_to_name", s.allottedToName); o.put("allotted_by_name", s.allottedByName); o.put("allotted_at", s.allottedAt);
    return o;
  }
  private static SharedCust fromJson(JSONObject r) {
    SharedCust s = new SharedCust();
    s.syncUid = safe(r.optString("sync_uid", "")); s.name = safe(r.optString("name", "")); s.phone = safe(r.optString("phone", ""));
    s.city = safe(r.optString("city", "")); s.notes = safe(r.optString("notes", "")); s.createdAt = safe(r.optString("created_at", ""));
    s.updatedAt = r.optLong("updated_at", 0L); s.deleted = r.optInt("deleted", 0); s.createdByName = safeOr(r.optString("created_by_name", ""), "Admin");
    s.allottedToKey = safe(r.optString("allotted_to_key", "")); s.allottedToName = safe(r.optString("allotted_to_name", ""));
    s.allottedByName = safe(r.optString("allotted_by_name", "")); s.allottedAt = r.optLong("allotted_at", 0L); return s;
  }
  private static String base() { String u = CloudSync.SUPABASE_URL == null ? "" : CloudSync.SUPABASE_URL.trim(); while (u.endsWith("/")) u = u.substring(0, u.length() - 1); return u; }
  private static void applyAuth(HttpURLConnection c) { String k = CloudSync.SUPABASE_KEY == null ? "" : CloudSync.SUPABASE_KEY.trim(); c.setRequestProperty("apikey", k); if (!k.startsWith("sb_publishable_")) c.setRequestProperty("Authorization", "Bearer " + k); }
  private static String httpGet(String u) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
    try { c.setRequestMethod("GET"); c.setConnectTimeout(10000); c.setReadTimeout(10000); applyAuth(c); int cd = c.getResponseCode();
      InputStream is = cd >= 200 && cd < 300 ? c.getInputStream() : c.getErrorStream();
      BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)); StringBuilder sb = new StringBuilder(); String ln;
      while ((ln = br.readLine()) != null) sb.append(ln); br.close(); if (cd < 200 || cd >= 300) throw new Exception("HTTP " + cd); return sb.toString();
    } finally { c.disconnect(); }
  }
  private static void httpUpsert(String t, String conf, JSONArray body) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(base() + "/rest/v1/" + t + "?on_conflict=" + URLEncoder.encode(conf, "UTF-8")).openConnection();
    try { c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(10000); c.setReadTimeout(12000); applyAuth(c);
      c.setRequestProperty("Content-Type", "application/json; charset=utf-8"); c.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");
      OutputStream os = c.getOutputStream(); os.write(body.toString().getBytes(StandardCharsets.UTF_8)); os.flush(); os.close();
      if (c.getResponseCode() < 200 || c.getResponseCode() >= 300) throw new Exception("HTTP " + c.getResponseCode());
    } finally { c.disconnect(); }
  }
  private static ArrayAdapter<String> makeAdapter(Context c, final ThemeEngine.Palette p, List<String> items) {
    return new ArrayAdapter<String>(c, android.R.layout.simple_spinner_item, items) {
      @Override public View getView(int pos, View cv, ViewGroup pr) { TextView tv = (TextView) super.getView(pos, cv, pr); tv.setTextColor(p.text); tv.setPadding(UiKit.dp(getContext(), 10), UiKit.dp(getContext(), 10), UiKit.dp(getContext(), 10), UiKit.dp(getContext(), 10)); return tv; }
      @Override public View getDropDownView(int pos, View cv, ViewGroup pr) { TextView tv = (TextView) super.getDropDownView(pos, cv, pr); tv.setTextColor(p.text); tv.setBackgroundColor(p.card); tv.setPadding(UiKit.dp(getContext(), 12), UiKit.dp(getContext(), 10), UiKit.dp(getContext(), 12), UiKit.dp(getContext(), 10)); return tv; }
    };
  }
  private static LinearLayout allotRow(Activity a, ThemeEngine.Palette p, String t, String s, boolean sel, View.OnClickListener clk) {
    LinearLayout r = new LinearLayout(a); r.setOrientation(LinearLayout.VERTICAL); r.setPadding(UiKit.dp(a, 12), UiKit.dp(a, 10), UiKit.dp(a, 12), UiKit.dp(a, 10));
    r.setBackground(UiKit.roundedRect(p.inputBg, sel ? p.accent : p.border, UiKit.dp(a, 1), UiKit.dp(a, 10)));
    TextView tv = new TextView(a); tv.setText(t + (sel ? " \u2713" : "")); tv.setTextColor(sel ? p.accent : p.text); tv.setTypeface(Typeface.DEFAULT_BOLD); r.addView(tv);
    if (!s.isEmpty()) { TextView sb = new TextView(a); sb.setText(s); sb.setTextColor(p.muted); sb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f); r.addView(sb); }
    r.setOnClickListener(clk); return r;
  }
  private static void addField(Activity a, LinearLayout par, String lbl, View v) { LinearLayout.LayoutParams lp = UiKit.fullWidthLp(a, 3); lp.topMargin = UiKit.dp(a, 8); par.addView(UiKit.label(a, lbl), lp); par.addView(v, UiKit.fullWidthLp(a, 0)); }
  private static TextView pill(Activity a, String txt, int bg, int fg, int st, View.OnClickListener clk) { TextView tv = new TextView(a); tv.setText(txt); tv.setTextColor(fg); tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f); tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD)); tv.setPadding(UiKit.dp(a, 11), UiKit.dp(a, 6), UiKit.dp(a, 11), UiKit.dp(a, 6)); tv.setBackground(UiKit.roundedRect(bg, st, st == 0 ? 0 : UiKit.dp(a, 1), UiKit.dp(a, 999))); tv.setOnClickListener(clk); return tv; }
  private static LinearLayout.LayoutParams gap(Activity a) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = UiKit.dp(a, 6); return lp; }
  private static String sigOf(List<SharedCust> ls) { StringBuilder sb = new StringBuilder(); for (int i = 0; i < ls.size(); i++) { SharedCust s = ls.get(i); sb.append(s.syncUid).append('|').append(s.updatedAt).append('|').append(s.allottedToKey).append('|').append(s.allottedToName).append('|').append(s.name).append('|').append(s.phone).append(';'); } return sb.toString(); }
  private static String actorName(Activity a, UserDb db) { return TeamAdminSync.isSuperAdmin(a, db) ? "Admin" : safeOr(db.getSessionName(), "Admin"); }
  private static String todayIso() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }
  private static boolean dead(Activity a) { return a == null || a.isFinishing() || a.isDestroyed(); }
  private static String safe(String s) { return s == null ? "" : s.trim(); }
  private static String safeOr(String s, String d) { String t = safe(s); return t.isEmpty() ? d : t; }
  public static boolean matchesQuery(SharedCust sc, String rawQ) {
    String q = safe(rawQ);
    if (q.isEmpty()) return true;
    String onlyPh = q.replaceAll("[+0-9\\s\\-()]", "");
    String qd = q.replaceAll("[^0-9]", "");
    if (onlyPh.isEmpty() && !qd.isEmpty()) {
      String pd = safe(sc.phone).replaceAll("[^0-9]", "");
      if (pd.contains(qd)) return true;
      String qc = qd;
      while (qc.length() > 10 && qc.startsWith("0")) qc = qc.substring(1);
      if (qc.length() == 12 && qc.startsWith("91")) qc = qc.substring(2);
      if (!qc.isEmpty() && pd.contains(qc)) return true;
    }
    String ql = q.toLowerCase(Locale.US);
    return safe(sc.name).toLowerCase(Locale.US).contains(ql)
        || safe(sc.phone).toLowerCase(Locale.US).contains(ql)
        || safe(sc.city).toLowerCase(Locale.US).contains(ql)
        || safe(sc.notes).toLowerCase(Locale.US).contains(ql)
        || safe(sc.allottedToName).toLowerCase(Locale.US).contains(ql)
        || safe(sc.createdByName).toLowerCase(Locale.US).contains(ql);
  }
  public static int[] renderSectionFiltered(final Activity act, final UserDb db,
      final CatalogStore catalog, LinearLayout host, NewEnqCb enqCb,
      final Runnable onChanged, String rawQ, boolean allowFetch) {
    if (db == null || host == null) return new int[]{0, 0};
    String q = safe(rawQ); ThemeEngine.Palette p = ThemeEngine.current(act);
    boolean isAdmin = TeamAdminSync.isAdmin(act, db);
    List<SharedCust> rawAll = filterVisible(act, db, readLocal(db, "WHERE COALESCE(deleted,0)=0"), isAdmin);
    List<SharedCust> all = new ArrayList<SharedCust>();
    Set<String> seen = new HashSet<String>();
    for (int i = 0; i < rawAll.size(); i++) {
      SharedCust sc = rawAll.get(i); String np = normPhone(sc.phone);
      if (np.length() >= 9 && !seen.add(np)) continue;
      all.add(sc);
    }
    if (allowFetch) fetchIfStale(act, db, false, onChanged);
    List<SharedCust> shown = new ArrayList<SharedCust>();
    for (int i = 0; i < all.size(); i++) if (matchesQuery(all.get(i), q)) shown.add(all.get(i));
    if (!q.isEmpty() && shown.isEmpty()) return new int[]{0, all.size()};
    LinearLayout hdr = new LinearLayout(act); hdr.setOrientation(LinearLayout.HORIZONTAL); hdr.setGravity(Gravity.CENTER_VERTICAL);
    TextView t = new TextView(act); t.setText((isAdmin ? "Team Shared Customers" : "Allotted Customers") + " (" + (q.isEmpty() ? all.size() : shown.size()) + ")");
    t.setTextColor(p.accent); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.8f); t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
    hdr.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    hdr.addView(pill(act, "\u21BB Refresh", p.inputBg, p.accent, p.border, new View.OnClickListener() {
      @Override public void onClick(View v) { fetchIfStale(act, db, true, onChanged); }
    }));
    host.addView(hdr, UiKit.fullWidthLp(act, 8));
    if (shown.isEmpty()) {
      TextView em = new TextView(act); em.setText(isAdmin ? "No shared customers yet." : "No customers allotted to you yet.");
      em.setTextColor(p.muted); em.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f); host.addView(em, UiKit.fullWidthLp(act, 8));
    } else {
      for (int i = 0; i < shown.size(); i++) host.addView(buildCard(act, db, catalog, p, shown.get(i), isAdmin, enqCb, onChanged), UiKit.fullWidthLp(act, 8));
    }
    return new int[]{shown.size(), all.size()};
  }
  public static String normPhone(String raw) {
    String d = safe(raw).replaceAll("[^0-9]", "");
    if (d.length() == 13 && d.startsWith("910")) d = d.substring(3);
    while (d.length() > 10 && d.startsWith("0")) d = d.substring(1);
    if (d.length() == 12 && d.startsWith("91")) d = d.substring(2);
    return d;
  }
  public static Set<String> activePhoneSet(UserDb db) { return activePhoneSet(null, db); }
  public static Set<String> activePhoneSet(Context ctx, UserDb db) {
    Set<String> out = new HashSet<String>();
    boolean isAdmin = ctx != null && TeamAdminSync.isAdmin(ctx, db);
    List<SharedCust> list = filterVisible(ctx, db, readLocal(db, "WHERE COALESCE(deleted,0)=0"), isAdmin);
    for (int i = 0; i < list.size(); i++) {
      String np = normPhone(list.get(i).phone);
      if (np.length() >= 9) out.add(np);
    }
    return out;
  }
  public static SharedCust findByPhone(UserDb db, String rawPhone, String excludeUid) {
    String np = normPhone(rawPhone); if (np.length() < 9 || db == null) return null;
    String ex = safe(excludeUid);
    List<SharedCust> list = readLocal(db, "WHERE COALESCE(deleted,0)=0");
    for (int i = 0; i < list.size(); i++) {
      SharedCust s = list.get(i);
      if (!ex.isEmpty() && ex.equals(s.syncUid)) continue;
      if (np.equals(normPhone(s.phone))) return s;
    }
    return null;
  }
  private static boolean isVisibleToUser(Context ctx, UserDb db, SharedCust sc, boolean isAdmin) {
    if (isAdmin) return true;
    if (db == null || sc == null) return false;
    String myKey = safe(UserDb.computeOwnerKey(db.getSessionPhone(), db.getSessionEmail()));
    String toKey = safe(sc.allottedToKey);
    return !myKey.isEmpty() && !toKey.isEmpty() && myKey.equalsIgnoreCase(toKey);
  }
  private static List<SharedCust> filterVisible(Context ctx, UserDb db, List<SharedCust> src, boolean isAdmin) {
    if (isAdmin) return src;
    List<SharedCust> out = new ArrayList<SharedCust>();
    for (int i = 0; i < src.size(); i++) {
      if (isVisibleToUser(ctx, db, src.get(i), false)) out.add(src.get(i));
    }
    return out;
  }
}
