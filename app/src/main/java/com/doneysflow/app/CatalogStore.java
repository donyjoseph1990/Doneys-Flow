package com.doneysflow.app;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

public class CatalogStore {
    public static final String KIND_SOURCE = "source";
    public static final String KIND_FINANCE = "finance";

    private static final String[] DEFAULT_SOURCES = {
            "Walk-in", "Phone Call", "Referral", "Showroom Event", "Website", "Existing Customer"
    };
    private static final String[] DEFAULT_FINANCE = {
            "Finance", "Cash", "Exchange + Finance", "Undecided"
    };

    public static class Customer {
        public long id;
        public String name = "";
        public String phone = "";
        public String city = "";
        public String notes = "";
        public String createdAt = "";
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
        ensureDefaultOptions();
    }

    private void ensureDefaultOptions() {
        seedKindIfNeeded(KIND_SOURCE, DEFAULT_SOURCES);
        seedKindIfNeeded(KIND_FINANCE, DEFAULT_FINANCE);
    }

    private void seedKindIfNeeded(String kind, String[] defaults) {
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
                    sqlDb.insert("custom_options", null, cv);
                }
                sqlDb.setTransactionSuccessful();
            } finally {
                sqlDb.endTransaction();
            }
        }
    }

    // ---- Custom Options (Source / Purchase Type) ----

    public List<OptionItem> getOptions(String kind) {
        ensureDefaultOptions();
        List<OptionItem> list = new ArrayList<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT id, kind, label, sort_order FROM custom_options WHERE kind = ? ORDER BY sort_order ASC, id ASC",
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
        String clean = safe(label);
        if (clean.isEmpty()) return false;
        List<OptionItem> existing = getOptions(kind);
        int maxOrder = 0;
        for (OptionItem o : existing) {
            if (o.label.equalsIgnoreCase(clean)) return false;
            if (o.sortOrder > maxOrder) maxOrder = o.sortOrder;
        }
        ContentValues cv = new ContentValues();
        cv.put("kind", kind);
        cv.put("label", clean);
        cv.put("sort_order", maxOrder + 1);
        db.getWritableDatabase().insert("custom_options", null, cv);
        return true;
    }

    public boolean updateOption(long id, String kind, String newLabel) {
        String clean = safe(newLabel);
        if (clean.isEmpty()) return false;
        List<OptionItem> existing = getOptions(kind);
        for (OptionItem o : existing) {
            if (o.id != id && o.label.equalsIgnoreCase(clean)) return false;
        }
        ContentValues cv = new ContentValues();
        cv.put("label", clean);
        db.getWritableDatabase().update("custom_options", cv, "id = ?", new String[]{String.valueOf(id)});
        return true;
    }

    public boolean deleteOption(long id, String kind) {
        List<OptionItem> existing = getOptions(kind);
        if (existing.size() <= 1) return false;
        db.getWritableDatabase().delete("custom_options", "id = ?", new String[]{String.valueOf(id)});
        return true;
    }

    // ---- Customers (App-Only Directory) ----

    public List<Customer> getCustomers() {
        List<Customer> list = new ArrayList<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT id, name, phone, city, notes, created_at FROM customers ORDER BY id DESC", null);
        try {
            while (c.moveToNext()) {
                Customer cu = new Customer();
                cu.id = c.getLong(0);
                cu.name = safe(c.getString(1));
                cu.phone = safe(c.getString(2));
                cu.city = safe(c.getString(3));
                cu.notes = safe(c.getString(4));
                cu.createdAt = safe(c.getString(5));
                list.add(cu);
            }
        } finally {
            c.close();
        }
        return list;
    }

    public long saveCustomer(Customer cu) {
        ContentValues cv = new ContentValues();
        cv.put("name", safe(cu.name));
        cv.put("phone", safe(cu.phone));
        cv.put("city", safe(cu.city));
        cv.put("notes", safe(cu.notes));
        if (cu.id > 0) {
            db.getWritableDatabase().update("customers", cv, "id = ?", new String[]{String.valueOf(cu.id)});
            return cu.id;
        }
        cv.put("created_at", cu.createdAt.isEmpty() ? EnquiryStore.todayIso() : cu.createdAt);
        long id = db.getWritableDatabase().insert("customers", null, cv);
        cu.id = id;
        return id;
    }

    public void deleteCustomer(long id) {
        db.getWritableDatabase().delete("customers", "id = ?", new String[]{String.valueOf(id)});
    }

    public void syncCustomerFromEnquiry(String name, String phone, String city) {
        String cleanPhone = digitsOnly(phone);
        if (safe(name).isEmpty() || cleanPhone.isEmpty()) return;
        List<Customer> all = getCustomers();
        for (Customer cu : all) {
            if (digitsOnly(cu.phone).equals(cleanPhone)) {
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
        Cursor c = db.getReadableDatabase().rawQuery("SELECT phone FROM enquiries", null);
        try {
            while (c.moveToNext()) {
                if (digitsOnly(c.getString(0)).equals(target)) count++;
            }
        } finally {
            c.close();
        }
        return count;
    }

    // ---- Vehicles Catalog ----

    public List<Vehicle> getVehicles() {
        List<Vehicle> list = new ArrayList<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT id, brand, model, variant, fuel, price, stock, td_available, notes, created_at "
                        + "FROM vehicles ORDER BY id DESC", null);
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
        ContentValues cv = new ContentValues();
        cv.put("brand", safe(v.brand));
        cv.put("model", safe(v.model));
        cv.put("variant", safe(v.variant));
        cv.put("fuel", safe(v.fuel).isEmpty() ? "Petrol" : safe(v.fuel));
        cv.put("price", safe(v.price));
        cv.put("stock", safe(v.stock).isEmpty() ? "In Stock" : safe(v.stock));
        cv.put("td_available", v.tdAvailable ? 1 : 0);
        cv.put("notes", safe(v.notes));
        if (v.id > 0) {
            db.getWritableDatabase().update("vehicles", cv, "id = ?", new String[]{String.valueOf(v.id)});
            return v.id;
        }
        cv.put("created_at", v.createdAt.isEmpty() ? EnquiryStore.todayIso() : v.createdAt);
        long id = db.getWritableDatabase().insert("vehicles", null, cv);
        v.id = id;
        return id;
    }

    public void updateVehicleTd(long id, boolean available) {
        ContentValues cv = new ContentValues();
        cv.put("td_available", available ? 1 : 0);
        db.getWritableDatabase().update("vehicles", cv, "id = ?", new String[]{String.valueOf(id)});
    }

    public void deleteVehicle(long id) {
        db.getWritableDatabase().delete("vehicles", "id = ?", new String[]{String.valueOf(id)});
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
}
