package com.doneysflow.app;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class CatalogStore {
    public static final String KIND_SOURCE = "source";
    public static final String KIND_FINANCE = "finance";
    public static final String KIND_BRAND = "veh_brand";
    private static final String PREFIX_MODEL = "veh_model:";
    private static final String PREFIX_VARIANT = "veh_variant:";
    private static final String META_SKODA_SEEDED = "skoda_catalog_seeded_v1";

    private static final String[] DEFAULT_SOURCES = {
            "Walk-in", "Phone Call", "Referral", "Showroom Event", "Website", "Existing Customer"
    };
    private static final String[] DEFAULT_FINANCE = {
            "Finance", "Cash", "Exchange + Finance", "Undecided"
    };

    private static final String[] SKODA_MODELS = {
            "Kylaq", "Kushaq", "Slavia", "Kodiaq", "Kodiaq RS", "Octavia RS", "Superb"
    };

    private static final String[][] SKODA_VARIANTS = {
            {
                    "Classic 1.0 TSI MT", "Classic+ 1.0 TSI MT", "Classic+ 1.0 TSI AT",
                    "Signature 1.0 TSI MT", "Signature 1.0 TSI AT",
                    "Signature+ 1.0 TSI MT", "Signature+ 1.0 TSI AT",
                    "Sportline 1.0 TSI MT", "Sportline 1.0 TSI AT",
                    "Prestige 1.0 TSI MT", "Prestige 1.0 TSI AT",
                    "Prestige+ 1.0 TSI MT", "Prestige+ 1.0 TSI AT"
            },
            {
                    "Classic+ 1.0 TSI MT", "Classic+ 1.0 TSI AT",
                    "Signature 1.0 TSI MT", "Signature 1.0 TSI AT",
                    "Sportline 1.0 TSI MT", "Sportline 1.0 TSI AT",
                    "Prestige 1.0 TSI MT", "Prestige 1.0 TSI AT", "Prestige 1.5 TSI DSG",
                    "Monte Carlo 1.0 TSI AT", "Monte Carlo 1.5 TSI DSG"
            },
            {
                    "Classic 1.0 TSI MT", "Classic+ 1.0 TSI MT", "Classic+ 1.0 TSI AT",
                    "Signature 1.0 TSI MT", "Signature 1.0 TSI AT",
                    "Sportline 1.0 TSI MT", "Sportline 1.0 TSI AT",
                    "Prestige 1.0 TSI MT", "Prestige 1.0 TSI AT", "Prestige 1.5 TSI DSG",
                    "Monte Carlo 1.0 TSI AT", "Monte Carlo 1.5 TSI DSG"
            },
            {
                    "Lounge 2.0 TSI DSG (5-Seat)",
                    "Sportline 2.0 TSI DSG (7-Seat)",
                    "Selection L&K 2.0 TSI DSG (7-Seat)"
            },
            {
                    "RS 2.0 TSI DSG (7-Seat)"
            },
            {
                    "RS 2.0 TSI DSG"
            },
            {
                    "L&K 2.0 TSI DSG"
            }
    };

    public static class Customer {
        public long id;
        public String name = "";
        public String phone = "";
        public String city = "";
        public String notes = "";
        public String createdAt = "";
        public boolean favorite = false;
    }

    public static class Vehicle {
        public long id;
        public String brand = "";
        public String model = "";
        public String variant = "";
        public String fuel = "Petrol";
        public String price = "";
        public String stock = "In Stock";
        public boolean tdAvailable = true;
        public String notes = "";
        public String createdAt = "";
        public String photoFrontB64 = "";
        public String photoSideB64 = "";
        public String photoBackB64 = "";

        public String displayLabel() {
            StringBuilder sb = new StringBuilder();
            if (brand != null && !brand.trim().isEmpty()) {
                sb.append(brand.trim()).append(" ");
            }
            sb.append(model == null ? "" : model.trim());
            if (variant != null && !variant.trim().isEmpty()) {
                sb.append(" - ").append(variant.trim());
            }
            return sb.toString().trim();
        }
    }

    public static class OptionItem {
        public long id;
        public String kind = "";
        public String label = "";
        public int sortOrder;
    }

    private final UserDb db;

    public CatalogStore(UserDb db) {
        this.db = db;
        if (db.isLoggedIn()) {
            ensureDefaultOptions();
            ensureSkodaSeeded();
        }
    }

    public static String kindModels(String brand) {
        return PREFIX_MODEL + keyNorm(brand);
    }

    public static String kindVariants(String brand, String model) {
        return PREFIX_VARIANT + keyNorm(brand) + ":" + keyNorm(model);
    }

    private static String keyNorm(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.US);
    }

    public String deterministicOptionUid(String kind, String label) {
        String base = db.getOwnerKey() + "|" + keyNorm(kind) + "|" + keyNorm(label);
        return "opt_" + shortHash(base);
    }

    private static String shortHash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 12 && i < hash.length; i++) {
                sb.append(String.format(Locale.US, "%02x", hash[i] & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(Math.abs(input.hashCode()));
        }
    }

    public void ensureSeedsReady() {
        ensureDefaultOptions();
        ensureSkodaSeeded();
    }

    private void ensureDefaultOptions() {
        seedKindIfNeeded(KIND_SOURCE, DEFAULT_SOURCES);
        seedKindIfNeeded(KIND_FINANCE, DEFAULT_FINANCE);
    }

    private void ensureSkodaSeeded() {
        try {
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        Cursor c = sqlDb.rawQuery("SELECT v FROM meta WHERE k = ? LIMIT 1", new String[]{META_SKODA_SEEDED});
        boolean seeded = false;
        try {
            if (c.moveToFirst() && "1".equals(c.getString(0))) {
                seeded = true;
            }
        } finally {
            c.close();
        }
        if (seeded) return;

        sqlDb.beginTransaction();
        try {
            insertSeedOptionIfMissing(sqlDb, KIND_BRAND, "Skoda", 1);
            String mKind = kindModels("Skoda");
            for (int i = 0; i < SKODA_MODELS.length; i++) {
                String model = SKODA_MODELS[i];
                insertSeedOptionIfMissing(sqlDb, mKind, model, i + 1);
                String vKind = kindVariants("Skoda", model);
                String[] vars = SKODA_VARIANTS[i];
                for (int j = 0; j < vars.length; j++) {
                    insertSeedOptionIfMissing(sqlDb, vKind, vars[j], j + 1);
                }
            }
            ContentValues mv = new ContentValues();
            mv.put("k", META_SKODA_SEEDED);
            mv.put("v", "1");
            sqlDb.insertWithOnConflict("meta", null, mv, SQLiteDatabase.CONFLICT_REPLACE);
            sqlDb.setTransactionSuccessful();
        } finally {
            sqlDb.endTransaction();
        }
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    private void insertSeedOptionIfMissing(SQLiteDatabase sqlDb, String kind, String label, int order) {
        try {
        Cursor c = sqlDb.rawQuery(
                "SELECT id FROM custom_options WHERE kind = ? AND LOWER(label) = LOWER(?) LIMIT 1",
                new String[]{kind, label});
        boolean exists = false;
        try {
            exists = c.moveToFirst();
        } finally {
            c.close();
        }
        if (!exists) {
            ContentValues cv = new ContentValues();
            cv.put("kind", kind);
            cv.put("label", label);
            cv.put("sort_order", order);
            cv.put("sync_uid", deterministicOptionUid(kind, label));
            cv.put("updated_at", 1L);
            cv.put("deleted", 0);
            sqlDb.insert("custom_options", null, cv);
        }
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    private void seedKindIfNeeded(String kind, String[] defaults) {
        try {
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        Cursor c = sqlDb.rawQuery(
                "SELECT COUNT(*) FROM custom_options WHERE kind = ?",
                new String[]{kind});
        int count = 0;
        try {
            if (c.moveToFirst()) count = c.getInt(0);
        } finally {
            c.close();
        }
        if (count == 0) {
            sqlDb.beginTransaction();
            try {
                for (int i = 0; i < defaults.length; i++) {
                    ContentValues cv = new ContentValues();
                    cv.put("kind", kind);
                    cv.put("label", defaults[i]);
                    cv.put("sort_order", i + 1);
                    cv.put("sync_uid", deterministicOptionUid(kind, defaults[i]));
                    cv.put("updated_at", 1L);
                    cv.put("deleted", 0);
                    sqlDb.insert("custom_options", null, cv);
                }
                sqlDb.setTransactionSuccessful();
            } finally {
                sqlDb.endTransaction();
            }
        }
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    // ---- Vehicle Brand / Model / Variant Dropdowns ----

    public List<String> getBrands() {
        ensureSkodaSeeded();
        return getOptionLabels(KIND_BRAND);
    }

    public List<String> getModels(String brand) {
        if (brand == null || brand.trim().isEmpty()) return new ArrayList<>();
        return getOptionLabels(kindModels(brand));
    }

    public List<String> getVariants(String brand, String model) {
        if (brand == null || brand.trim().isEmpty() || model == null || model.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return getOptionLabels(kindVariants(brand, model));
    }

    public void ensureVehicleOptionExists(String brand, String model, String variant) {
        String b = safe(brand);
        String m = safe(model);
        String v = safe(variant);
        if (!b.isEmpty()) {
            addOption(KIND_BRAND, b);
            if (!m.isEmpty()) {
                addOption(kindModels(b), m);
                if (!v.isEmpty()) {
                    addOption(kindVariants(b, m), v);
                }
            }
        }
    }

    // ---- Custom Options ----

    public List<OptionItem> getOptions(String kind) {
        if (KIND_SOURCE.equals(kind) || KIND_FINANCE.equals(kind)) {
            ensureDefaultOptions();
        } else if (KIND_BRAND.equals(kind)) {
            ensureSkodaSeeded();
        }
        List<OptionItem> list = new ArrayList<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT id, kind, label, sort_order FROM custom_options "
                        + "WHERE kind = ? AND COALESCE(deleted, 0) = 0 ORDER BY sort_order ASC, id ASC",
                new String[]{kind});
        try {
            while (c.moveToNext()) {
                OptionItem o = new OptionItem();
                o.id = c.getLong(0);
                o.kind = safe(c.getString(1));
                o.label = safe(c.getString(2));
                o.sortOrder = c.getInt(3);
                list.add(o);
            }
        } finally {
            c.close();
        }
        return list;
    }

    public List<String> getOptionLabels(String kind) {
        List<OptionItem> items = getOptions(kind);
        List<String> out = new ArrayList<>();
        for (OptionItem o : items) {
            if (!o.label.isEmpty()) out.add(o.label);
        }
        return out;
    }

    public boolean addOption(String kind, String label) {
        try {
        String clean = safe(label);
        if (clean.isEmpty()) return false;
        long now = System.currentTimeMillis();
        SQLiteDatabase sqlDb = db.getWritableDatabase();

        Cursor c = sqlDb.rawQuery(
                "SELECT id, COALESCE(deleted, 0) FROM custom_options WHERE kind = ? AND LOWER(label) = LOWER(?) LIMIT 1",
                new String[]{kind, clean});
        try {
            if (c.moveToFirst()) {
                long existingId = c.getLong(0);
                int del = c.getInt(1);
                if (del == 0) return false;
                ContentValues revive = new ContentValues();
                revive.put("label", clean);
                revive.put("deleted", 0);
                revive.put("updated_at", now);
                sqlDb.update("custom_options", revive, "id = ?", new String[]{String.valueOf(existingId)});
                return true;
            }
        } finally {
            c.close();
        }

        List<OptionItem> existing = getOptions(kind);
        int maxOrder = 0;
        for (OptionItem o : existing) {
            if (o.sortOrder > maxOrder) maxOrder = o.sortOrder;
        }
        ContentValues cv = new ContentValues();
        cv.put("kind", kind);
        cv.put("label", clean);
        cv.put("sort_order", maxOrder + 1);
        cv.put("sync_uid", deterministicOptionUid(kind, clean));
        cv.put("updated_at", now);
        cv.put("deleted", 0);
        sqlDb.insert("custom_options", null, cv);
        return true;
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public boolean updateOption(long id, String kind, String newLabel) {
        try {
        String clean = safe(newLabel);
        if (clean.isEmpty()) return false;
        List<OptionItem> existing = getOptions(kind);
        String oldLabel = "";
        for (OptionItem o : existing) {
            if (o.id == id) oldLabel = o.label;
            if (o.id != id && o.label.equalsIgnoreCase(clean)) return false;
        }
        long now = System.currentTimeMillis();
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        sqlDb.beginTransaction();
        try {
            ContentValues cv = new ContentValues();
            cv.put("label", clean);
            cv.put("updated_at", now);
            sqlDb.update("custom_options", cv, "id = ?", new String[]{String.valueOf(id)});

            if (!oldLabel.isEmpty() && !keyNorm(oldLabel).equals(keyNorm(clean))) {
                if (KIND_BRAND.equals(kind)) {
                    String oldM = kindModels(oldLabel);
                    String newM = kindModels(clean);
                    ContentValues mcv = new ContentValues();
                    mcv.put("kind", newM);
                    mcv.put("updated_at", now);
                    sqlDb.update("custom_options", mcv, "kind = ?", new String[]{oldM});

                    String oldVPref = PREFIX_VARIANT + keyNorm(oldLabel) + ":";
                    String newVPref = PREFIX_VARIANT + keyNorm(clean) + ":";
                    migrateKindPrefix(sqlDb, oldVPref, newVPref, now);
                } else if (kind.startsWith(PREFIX_MODEL)) {
                    String brandKey = kind.substring(PREFIX_MODEL.length());
                    String oldV = PREFIX_VARIANT + brandKey + ":" + keyNorm(oldLabel);
                    String newV = PREFIX_VARIANT + brandKey + ":" + keyNorm(clean);
                    ContentValues vcv = new ContentValues();
                    vcv.put("kind", newV);
                    vcv.put("updated_at", now);
                    sqlDb.update("custom_options", vcv, "kind = ?", new String[]{oldV});
                }
            }
            sqlDb.setTransactionSuccessful();
        } finally {
            sqlDb.endTransaction();
        }
        return true;
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    private void migrateKindPrefix(SQLiteDatabase sqlDb, String oldPrefix, String newPrefix, long now) {
        try {
        List<Long> ids = new ArrayList<>();
        List<String> newKinds = new ArrayList<>();
        Cursor c = sqlDb.rawQuery(
                "SELECT id, kind FROM custom_options WHERE kind LIKE ?",
                new String[]{oldPrefix + "%"});
        try {
            while (c.moveToNext()) {
                long rowId = c.getLong(0);
                String k = c.getString(1);
                if (k != null && k.startsWith(oldPrefix)) {
                    ids.add(rowId);
                    newKinds.add(newPrefix + k.substring(oldPrefix.length()));
                }
            }
        } finally {
            c.close();
        }
        for (int i = 0; i < ids.size(); i++) {
            ContentValues cv = new ContentValues();
            cv.put("kind", newKinds.get(i));
            cv.put("updated_at", now);
            sqlDb.update("custom_options", cv, "id = ?", new String[]{String.valueOf(ids.get(i))});
        }
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public boolean deleteOption(long id, String kind) {
        try {
        boolean mustKeepOne = KIND_SOURCE.equals(kind) || KIND_FINANCE.equals(kind) || KIND_BRAND.equals(kind);
        if (mustKeepOne && getOptions(kind).size() <= 1) {
            return false;
        }
        ContentValues cv = new ContentValues();
        cv.put("deleted", 1);
        cv.put("updated_at", System.currentTimeMillis());
        db.getWritableDatabase().update("custom_options", cv, "id = ?", new String[]{String.valueOf(id)});
        return true;
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    // ---- Customers ----

    public List<Customer> getCustomers() {
        List<Customer> list = new ArrayList<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT id, name, phone, city, notes, created_at, is_favorite FROM customers "
                        + "WHERE COALESCE(deleted, 0) = 0 ORDER BY id DESC", null);
        try {
            while (c.moveToNext()) {
                Customer cu = new Customer();
                cu.id = c.getLong(0);
                cu.name = safe(c.getString(1));
                cu.phone = safe(c.getString(2));
                cu.city = safe(c.getString(3));
                cu.notes = safe(c.getString(4));
                int favCol = c.getColumnIndex("is_favorite");
                cu.favorite = favCol >= 0 && c.getInt(favCol) == 1;
                cu.createdAt = safe(c.getString(5));
                list.add(cu);
            }
        } finally {
            c.close();
        }
        return list;
    }

    public long saveCustomer(Customer cu) {
        try {
        long now = System.currentTimeMillis();
        ContentValues cv = new ContentValues();
        cv.put("name", safe(cu.name));
        cv.put("phone", safe(cu.phone));
        cv.put("city", safe(cu.city));
        cv.put("notes", safe(cu.notes));
        cv.put("is_favorite", cu.favorite ? 1 : 0);
        cv.put("updated_at", now);
        cv.put("deleted", 0);
        if (cu.id > 0) {
            db.getWritableDatabase().update("customers", cv, "id = ?", new String[]{String.valueOf(cu.id)});
            return cu.id;
        }
        cv.put("created_at", cu.createdAt.isEmpty() ? EnquiryStore.todayIso() : cu.createdAt);
        cv.put("sync_uid", "cus_" + UUID.randomUUID().toString());
        long id = db.getWritableDatabase().insert("customers", null, cv);
        cu.id = id;
        return id;
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void deleteCustomer(long id) {
        try {
        ContentValues cv = new ContentValues();
        cv.put("deleted", 1);
        cv.put("updated_at", System.currentTimeMillis());
        db.getWritableDatabase().update("customers", cv, "id = ?", new String[]{String.valueOf(id)});
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void syncCustomerFromEnquiry(String name, String phone, String city) {
        String cleanPhone = normPhone(phone);
        if (safe(name).isEmpty() || cleanPhone.isEmpty()) return;
        List<Customer> all = getCustomers();
        for (Customer cu : all) {
            if (normPhone(cu.phone).equals(cleanPhone)) {
                return;
            }
        }
        Customer cu = new Customer();
        cu.name = safe(name);
        cu.phone = safe(phone);
        cu.city = safe(city);
        cu.notes = "Added from Enquiry";
        saveCustomer(cu);
    }

    public int countEnquiriesForPhone(String phone) {
        String target = digitsOnly(phone);
        if (target.isEmpty()) return 0;
        int count = 0;
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT phone FROM enquiries WHERE COALESCE(deleted, 0) = 0", null);
        try {
            while (c.moveToNext()) {
                if (digitsOnly(c.getString(0)).equals(target)) count++;
            }
        } finally {
            c.close();
        }
        return count;
    }

    // ---- Vehicles ----

    public List<Vehicle> getVehicles() {
        List<Vehicle> list = new ArrayList<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT id, brand, model, variant, fuel, price, stock, td_available, notes, created_at, "
                        + "COALESCE(photo_front_b64, ''), COALESCE(photo_side_b64, ''), COALESCE(photo_back_b64, '') "
                        + "FROM vehicles WHERE COALESCE(deleted, 0) = 0 ORDER BY id DESC", null);
        try {
            while (c.moveToNext()) {
                Vehicle v = new Vehicle();
                v.id = c.getLong(0);
                v.brand = safe(c.getString(1));
                v.model = safe(c.getString(2));
                v.variant = safe(c.getString(3));
                v.fuel = safe(c.getString(4));
                if (v.fuel.isEmpty()) v.fuel = "Petrol";
                v.price = safe(c.getString(5));
                v.stock = safe(c.getString(6));
                if (v.stock.isEmpty()) v.stock = "In Stock";
                v.tdAvailable = c.getInt(7) == 1;
                v.notes = safe(c.getString(8));
                v.createdAt = safe(c.getString(9));
                v.photoFrontB64 = safe(c.getString(10));
                v.photoSideB64 = safe(c.getString(11));
                v.photoBackB64 = safe(c.getString(12));
                list.add(v);
            }
        } finally {
            c.close();
        }
        return list;
    }

    public List<String> getVehicleDropdownLabels() {
        List<Vehicle> all = getVehicles();
        List<String> out = new ArrayList<>();
        for (Vehicle v : all) {
            String lbl = v.displayLabel();
            if (!lbl.isEmpty() && !containsIgnoreCase(out, lbl)) {
                out.add(lbl);
            }
        }
        return out;
    }

    public long saveVehicle(Vehicle v) {
        try {
        long now = System.currentTimeMillis();
        ContentValues cv = new ContentValues();
        cv.put("brand", safe(v.brand));
        cv.put("model", safe(v.model));
        cv.put("variant", safe(v.variant));
        cv.put("fuel", safe(v.fuel).isEmpty() ? "Petrol" : safe(v.fuel));
        cv.put("price", safe(v.price));
        cv.put("stock", safe(v.stock).isEmpty() ? "In Stock" : safe(v.stock));
        cv.put("td_available", v.tdAvailable ? 1 : 0);
        cv.put("notes", safe(v.notes));
        cv.put("updated_at", now);
        cv.put("deleted", 0);
        if (v.id > 0) {
            db.getWritableDatabase().update("vehicles", cv, "id = ?", new String[]{String.valueOf(v.id)});
            return v.id;
        }
        cv.put("created_at", v.createdAt.isEmpty() ? EnquiryStore.todayIso() : v.createdAt);
        cv.put("sync_uid", "veh_" + UUID.randomUUID().toString());
        long id = db.getWritableDatabase().insert("vehicles", null, cv);
        v.id = id;
        return id;
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void updateVehicleTd(long id, boolean available) {
        try {
        ContentValues cv = new ContentValues();
        cv.put("td_available", available ? 1 : 0);
        cv.put("updated_at", System.currentTimeMillis());
        db.getWritableDatabase().update("vehicles", cv, "id = ?", new String[]{String.valueOf(id)});
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public void deleteVehicle(long id) {
        try {
        ContentValues cv = new ContentValues();
        cv.put("deleted", 1);
        cv.put("updated_at", System.currentTimeMillis());
        db.getWritableDatabase().update("vehicles", cv, "id = ?", new String[]{String.valueOf(id)});
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public static String digitsOnly(String s) {
        return s == null ? "" : s.replaceAll("[^0-9]", "");
    }

    private boolean containsIgnoreCase(List<String> list, String target) {
        for (String item : list) {
            if (item.equalsIgnoreCase(target)) return true;
        }
        return false;
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    public void updateCustomerFavorite(long id, boolean value) {
        try {
        SQLiteDatabase sqlDb = db.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_favorite", value ? 1 : 0);
        try { cv.put("updated_at", System.currentTimeMillis()); } catch (Exception ignored) {}
        sqlDb.update("customers", cv, "id = ?", new String[]{String.valueOf(id)});
        
    
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }


    public void updateVehiclePhotos(long id, String frontB64, String sideB64, String backB64) {
        try {
            ContentValues cv = new ContentValues();
            cv.put("photo_front_b64", safe(frontB64));
            cv.put("photo_side_b64", safe(sideB64));
            cv.put("photo_back_b64", safe(backB64));
            cv.put("updated_at", System.currentTimeMillis());
            db.getWritableDatabase().update("vehicles", cv, "id = ?",
                    new String[]{String.valueOf(id)});
        } finally {
            AutoBackupManager.notifyDataChanged();
        }
    }

    public Vehicle getVehicleById(long id) {
        List<Vehicle> all = getVehicles();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == id) return all.get(i);
        }
        return null;
    }

    public long findLatestVehicleIdByLabel(String label) {
        String target = safe(label);
        if (target.isEmpty()) return -1L;
        List<Vehicle> all = getVehicles();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).displayLabel().equalsIgnoreCase(target)) {
                return all.get(i).id;
            }
        }
        return -1L;
    }

    public static String normPhone(String raw) {
        String d = (raw == null ? "" : raw.trim()).replaceAll("[^0-9]", "");
        if (d.length() == 13 && d.startsWith("910")) d = d.substring(3);
        while (d.length() > 10 && d.startsWith("0")) d = d.substring(1);
        if (d.length() == 12 && d.startsWith("91")) d = d.substring(2);
        return d;
    }
    public Customer findCustomerByPhone(String rawPhone, long excludeId) {
        String np = normPhone(rawPhone);
        if (np.length() < 9) return null;
        List<Customer> all = getCustomers();
        for (int i = 0; i < all.size(); i++) {
            Customer cu = all.get(i);
            if (excludeId > 0 && cu.id == excludeId) continue;
            if (np.equals(normPhone(cu.phone))) return cu;
        }
        return null;
    }
}
