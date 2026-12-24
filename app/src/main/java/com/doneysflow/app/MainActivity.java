package com.doneysflow.app;

import android.app.Activity;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private FlowDb db;
    private LinearLayout listBox;

    static class FlowDb extends SQLiteOpenHelper {
        FlowDb(Activity ctx) { super(ctx, "doneys_flow.db", null, 1); }
        @Override public void onCreate(SQLiteDatabase d) {
            d.execSQL("CREATE TABLE enquiries (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, status TEXT, remark TEXT, next_date TEXT, test_drive INTEGER, f2f_meet INTEGER)");
        }
        @Override public void onUpgrade(SQLiteDatabase d, int o, int n) {}
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        db = new FlowDb(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.parseColor("#0E1117"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 48, 36, 64);
        sv.addView(root);

        TextView title = new TextView(this);
        title.setText("Doney's Flow");
        title.setTextColor(Color.WHITE);
        title.setTextSize(24f);
        root.addView(title);

        final EditText etName = new EditText(this); etName.setHint("Customer / Enquiry"); etName.setTextColor(Color.WHITE); etName.setHintTextColor(Color.GRAY);
        final EditText etStatus = new EditText(this); etStatus.setHint("Status (Hot / Warm / Booked)"); etStatus.setTextColor(Color.WHITE); etStatus.setHintTextColor(Color.GRAY);
        final EditText etRemark = new EditText(this); etRemark.setHint("Remark"); etRemark.setTextColor(Color.WHITE); etRemark.setHintTextColor(Color.GRAY);
        final EditText etNext = new EditText(this); etNext.setHint("Next Follow-up Date (YYYY-MM-DD)"); etNext.setTextColor(Color.WHITE); etNext.setHintTextColor(Color.GRAY);
        final CheckBox cbTd = new CheckBox(this); cbTd.setText("Test Drive (Yes/No)"); cbTd.setTextColor(Color.WHITE);
        final CheckBox cbF2f = new CheckBox(this); cbF2f.setText("Home / F2F Meet (Yes/No)"); cbF2f.setTextColor(Color.WHITE);

        Button btnSave = new Button(this);
        btnSave.setText("+ Save Enquiry");
        root.addView(etName); root.addView(etStatus); root.addView(etRemark); root.addView(etNext);
        root.addView(cbTd); root.addView(cbF2f); root.addView(btnSave);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(0, 28, 0, 0);
        root.addView(listBox);

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String n = etName.getText().toString().trim();
                if (n.isEmpty()) { Toast.makeText(MainActivity.this, "Enter enquiry name", Toast.LENGTH_SHORT).show(); return; }
                ContentValues cv = new ContentValues();
                cv.put("name", n);
                cv.put("status", etStatus.getText().toString().trim());
                cv.put("remark", etRemark.getText().toString().trim());
                cv.put("next_date", etNext.getText().toString().trim());
                cv.put("test_drive", cbTd.isChecked() ? 1 : 0);
                cv.put("f2f_meet", cbF2f.isChecked() ? 1 : 0);
                db.getWritableDatabase().insert("enquiries", null, cv);
                etName.setText(""); etRemark.setText("");
                refreshList();
            }
        });

        refreshList();
        setContentView(sv);
    }

    private void refreshList() {
        listBox.removeAllViews();
        Cursor c = db.getReadableDatabase().rawQuery("SELECT name, status, remark, next_date, test_drive, f2f_meet FROM enquiries ORDER BY id DESC", null);
        try {
            while (c.moveToNext()) {
                TextView row = new TextView(this);
                row.setTextColor(Color.parseColor("#E2E8F0"));
                row.setPadding(0, 14, 0, 14);
                row.setText(c.getString(0) + " • " + c.getString(1) + "\nNext: " + c.getString(3)
                        + " | TD: " + (c.getInt(4) == 1 ? "Yes" : "No")
                        + " | F2F: " + (c.getInt(5) == 1 ? "Yes" : "No")
                        + "\n" + c.getString(2));
                listBox.addView(row);
            }
        } finally { c.close(); }
    }
}
