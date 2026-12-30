package com.doneysflow.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Base64;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class VehiclePhotoHelper {
    public static final int REQ_PICK_FRONT = 4521;
    public static final int REQ_PICK_SIDE = 4522;
    public static final int REQ_PICK_BACK = 4523;
    private static final int MAX_DIM = 520;
    private static final int JPEG_QUALITY = 70;

    private static final LruCache<String, Bitmap> BMP_CACHE =
            new LruCache<String, Bitmap>(6 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };

    private static CatalogStore pendingCatalog = null;
    private static long pendingVehId = -1L;
    private static int pendingSlot = -1;
    private static Runnable pendingOnDone = null;

    public static int photoCount(String front, String side, String back) {
        int c = 0;
        if (!safe(front).isEmpty()) c++;
        if (!safe(side).isEmpty()) c++;
        if (!safe(back).isEmpty()) c++;
        return c;
    }

    public static Bitmap decodeCached(String b64) {
        String s = safe(b64);
        if (s.isEmpty()) return null;
        String key = cacheKey(s);
        Bitmap hit = BMP_CACHE.get(key);
        if (hit != null && !hit.isRecycled()) return hit;
        try {
            byte[] bytes = Base64.decode(s, Base64.DEFAULT);
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp != null) BMP_CACHE.put(key, bmp);
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String cacheKey(String s) {
        int n = s.length();
        return n + "_" + s.substring(0, Math.min(24, n))
                + "_" + s.substring(Math.max(0, n - 24));
    }

    public static View buildThumbView(
            final Activity act, ThemeEngine.Palette p,
            String frontB64, int sizeDp, int radiusDp,
            int countBadge, View.OnClickListener click) {
        int sz = UiKit.dp(act, sizeDp);
        final int rad = UiKit.dp(act, radiusDp);

        FrameLayout box = new FrameLayout(act);
        box.setBackground(UiKit.roundedRect(p.inputBg, p.border,
                UiKit.dp(act, 1), rad));
        box.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));

        Bitmap bmp = decodeCached(frontB64);
        if (bmp != null) {
            ImageView iv = new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0,
                            view.getWidth(), view.getHeight(), rad);
                }
            });
            iv.setClipToOutline(true);
            box.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));

            if (countBadge > 1) {
                TextView badge = new TextView(act);
                badge.setText(String.valueOf(countBadge));
                badge.setTextColor(Color.WHITE);
                badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setPadding(UiKit.dp(act, 4), UiKit.dp(act, 1),
                        UiKit.dp(act, 4), UiKit.dp(act, 1));
                badge.setBackground(UiKit.roundedRect(
                        Color.argb(185, 15, 23, 42), 0, 0, UiKit.dp(act, 6)));
                FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.END);
                blp.setMargins(0, 0, UiKit.dp(act, 3), UiKit.dp(act, 3));
                box.addView(badge, blp);
            }
        } else {
            LinearLayout ph = new LinearLayout(act);
            ph.setOrientation(LinearLayout.VERTICAL);
            ph.setGravity(Gravity.CENTER);
            TextView ic = new TextView(act);
            ic.setText("\uD83D\uDE97");
            ic.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeDp >= 52 ? 19f : 15f);
            ic.setGravity(Gravity.CENTER);
            ph.addView(ic);
            if (sizeDp >= 52) {
                TextView tx = new TextView(act);
                tx.setText("Add");
                tx.setTextColor(p.muted);
                tx.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
                tx.setTypeface(Typeface.DEFAULT_BOLD);
                ph.addView(tx);
            }
            box.addView(ph, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }

        if (click != null) box.setOnClickListener(click);
        return box;
    }

    public static void startPickPhoto(
            Activity act, CatalogStore catalog, long vehicleId,
            int slot, Runnable onDone) {
        pendingCatalog = catalog;
        pendingVehId = vehicleId;
        pendingSlot = slot;
        pendingOnDone = onDone;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        int req = slot == 0 ? REQ_PICK_FRONT
                : slot == 1 ? REQ_PICK_SIDE : REQ_PICK_BACK;
        try {
            act.startActivityForResult(i, req);
        } catch (Exception ex) {
            clearPending();
            Toast.makeText(act, "No image picker available",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private static void clearPending() {
        pendingCatalog = null;
        pendingVehId = -1L;
        pendingSlot = -1;
        pendingOnDone = null;
    }

    public static boolean handleActivityResult(
            final Activity act, int req, int res, Intent data) {
        if (req != REQ_PICK_FRONT && req != REQ_PICK_SIDE
                && req != REQ_PICK_BACK) {
            return false;
        }
        final CatalogStore cat = pendingCatalog;
        final long vid = pendingVehId;
        final int slot = pendingSlot;
        final Runnable onDone = pendingOnDone;
        clearPending();

        if (res != Activity.RESULT_OK || data == null
                || data.getData() == null || cat == null || vid <= 0) {
            return true;
        }
        final Uri uri = data.getData();
        Toast.makeText(act, "Processing photo...", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String b64 = encodeImageFromUri(act, uri);
                act.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isDead(act)) return;
                        if (b64 == null || b64.isEmpty()) {
                            Toast.makeText(act, "Could not read image",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        CatalogStore.Vehicle v = cat.getVehicleById(vid);
                        if (v == null) return;
                        String f = safe(v.photoFrontB64);
                        String s = safe(v.photoSideB64);
                        String b = safe(v.photoBackB64);
                        if (slot == 0) f = b64;
                        else if (slot == 1) s = b64;
                        else b = b64;
                        cat.updateVehiclePhotos(vid, f, s, b);
                        Toast.makeText(act,
                                (slot == 0 ? "Front" : slot == 1 ? "Side" : "Back")
                                        + " photo saved",
                                Toast.LENGTH_SHORT).show();
                        if (onDone != null) onDone.run();
                    }
                });
            }
        }).start();
        return true;
    }

    private static String encodeImageFromUri(Activity act, Uri uri) {
        try {
            int orient = ExifInterface.ORIENTATION_NORMAL;
            InputStream exifIn = null;
            try {
                exifIn = act.getContentResolver().openInputStream(uri);
                if (exifIn != null) {
                    ExifInterface ei = new ExifInterface(exifIn);
                    orient = ei.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL);
                }
            } catch (Throwable ignored) {
            } finally {
                if (exifIn != null) try { exifIn.close(); } catch (Exception ignored) {}
            }

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream bin = act.getContentResolver().openInputStream(uri);
            if (bin == null) return null;
            try {
                BitmapFactory.decodeStream(bin, null, bounds);
            } finally {
                try { bin.close(); } catch (Exception ignored) {}
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int sample = 1;
            int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxSide / (sample * 2) >= MAX_DIM) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            InputStream din = act.getContentResolver().openInputStream(uri);
            if (din == null) return null;
            Bitmap raw;
            try {
                raw = BitmapFactory.decodeStream(din, null, opts);
            } finally {
                try { din.close(); } catch (Exception ignored) {}
            }
            if (raw == null) return null;

            Bitmap rotated = rotateIfNeeded(raw, orient);
            if (rotated != raw) raw.recycle();

            Bitmap scaled = scaleDown(rotated, MAX_DIM);
            if (scaled != rotated) rotated.recycle();

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos);
            scaled.recycle();
            return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap rotateIfNeeded(Bitmap bmp, int orient) {
        int deg = 0;
        if (orient == ExifInterface.ORIENTATION_ROTATE_90) deg = 90;
        else if (orient == ExifInterface.ORIENTATION_ROTATE_180) deg = 180;
        else if (orient == ExifInterface.ORIENTATION_ROTATE_270) deg = 270;
        if (deg == 0) return bmp;
        Matrix m = new Matrix();
        m.postRotate(deg);
        return Bitmap.createBitmap(
                bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
    }

    private static Bitmap scaleDown(Bitmap bmp, int maxDim) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int largest = Math.max(w, h);
        if (largest <= maxDim) return bmp;
        float ratio = (float) maxDim / (float) largest;
        int nw = Math.max(1, Math.round(w * ratio));
        int nh = Math.max(1, Math.round(h * ratio));
        return Bitmap.createScaledBitmap(bmp, nw, nh, true);
    }

    public static void showPhotoManagerDialog(
            final Activity act, final CatalogStore catalog,
            final long vehicleId, final Runnable onChanged) {
        final ThemeEngine.Palette p = ThemeEngine.current(act);
        final CatalogStore.Vehicle v = catalog.getVehicleById(vehicleId);
        if (v == null) return;

        ScrollView sv = new ScrollView(act);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 12),
                UiKit.dp(act, 16), UiKit.dp(act, 10));
        sv.addView(body);

        TextView note = new TextView(act);
        note.setText("Front photo is used as the main vehicle image on cards & lookup.");
        note.setTextColor(p.subtext);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        body.addView(note, UiKit.fullWidthLp(act, 10));

        final AlertDialog[] dlgRef = new AlertDialog[1];
        String[] titles = {"Front Photo (Main)", "Side Photo", "Back Photo"};
        String[] vals = {
                safe(v.photoFrontB64), safe(v.photoSideB64), safe(v.photoBackB64)
        };

        for (int sIdx = 0; sIdx < 3; sIdx++) {
            final int slot = sIdx;
            final String cur = vals[sIdx];
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(UiKit.dp(act, 10), UiKit.dp(act, 10),
                    UiKit.dp(act, 10), UiKit.dp(act, 10));
            row.setBackground(UiKit.roundedRect(p.inputBg,
                    slot == 0 ? p.accent : p.border,
                    UiKit.dp(act, 1), UiKit.dp(act, 12)));

            View thumb = buildThumbView(act, p, cur, 62, 10, 0,
                    cur.isEmpty() ? null : new View.OnClickListener() {
                        @Override
                        public void onClick(View vw) {
                            showGalleryViewer(act, p, v.displayLabel(),
                                    v.photoFrontB64, v.photoSideB64,
                                    v.photoBackB64, slot, null);
                        }
                    });
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    UiKit.dp(act, 62), UiKit.dp(act, 62));
            tLp.rightMargin = UiKit.dp(act, 12);
            row.addView(thumb, tLp);

            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);

            TextView tvT = new TextView(act);
            tvT.setText(titles[slot]);
            tvT.setTextColor(p.text);
            tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            tvT.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            col.addView(tvT);

            TextView tvSt = new TextView(act);
            tvSt.setText(cur.isEmpty() ? "Not added" : "Saved \u2022 tap photo to view");
            tvSt.setTextColor(cur.isEmpty() ? p.muted : p.ok);
            tvSt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            col.addView(tvSt, UiKit.fullWidthLp(act, 6));

            LinearLayout btns = new LinearLayout(act);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            TextView bPick = EnquiryViews.filledChip(act, p,
                    cur.isEmpty() ? "Upload" : "Change",
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View vw) {
                            if (dlgRef[0] != null) dlgRef[0].dismiss();
                            startPickPhoto(act, catalog, vehicleId, slot,
                                    new Runnable() {
                                        @Override
                                        public void run() {
                                            if (onChanged != null) onChanged.run();
                                            if (!isDead(act)) {
                                                showPhotoManagerDialog(act, catalog,
                                                        vehicleId, onChanged);
                                            }
                                        }
                                    });
                        }
                    });
            bPick.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
            bPick.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 5),
                    UiKit.dp(act, 12), UiKit.dp(act, 5));
            LinearLayout.LayoutParams bpLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            bpLp.rightMargin = UiKit.dp(act, 6);
            btns.addView(bPick, bpLp);

            if (!cur.isEmpty()) {
                TextView bRem = new TextView(act);
                bRem.setText("Remove");
                bRem.setTextColor(p.err);
                bRem.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
                bRem.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                bRem.setPadding(UiKit.dp(act, 11), UiKit.dp(act, 5),
                        UiKit.dp(act, 11), UiKit.dp(act, 5));
                int eBg = Color.argb(p.isLight ? 28 : 44,
                        Color.red(p.err), Color.green(p.err), Color.blue(p.err));
                bRem.setBackground(UiKit.roundedRect(eBg, 0, 0, UiKit.dp(act, 999)));
                bRem.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View vw) {
                        String nf = slot == 0 ? "" : safe(v.photoFrontB64);
                        String ns = slot == 1 ? "" : safe(v.photoSideB64);
                        String nb = slot == 2 ? "" : safe(v.photoBackB64);
                        catalog.updateVehiclePhotos(vehicleId, nf, ns, nb);
                        if (dlgRef[0] != null) dlgRef[0].dismiss();
                        if (onChanged != null) onChanged.run();
                        showPhotoManagerDialog(act, catalog, vehicleId, onChanged);
                    }
                });
                btns.addView(bRem);
            }
            col.addView(btns);
            row.addView(col, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            body.addView(row, UiKit.fullWidthLp(act, 10));
        }

        final AlertDialog dlg = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle("Photos \u2022 " + v.displayLabel())
                .setView(sv)
                .setPositiveButton("Done", null)
                .create();
        dlgRef[0] = dlg;
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
            }
        });
        dlg.show();
    }

    public static void showGalleryViewer(
            final Activity act, final ThemeEngine.Palette p,
            final String title,
            final String frontB64, final String sideB64, final String backB64,
            final int startSlot, final Runnable onManagePhotos) {
        final String[] imgs = {safe(frontB64), safe(sideB64), safe(backB64)};
        final String[] labels = {"Front", "Side", "Back"};
        final int[] curSlot = {Math.max(0, Math.min(2, startSlot))};

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(act, 16), UiKit.dp(act, 12),
                UiKit.dp(act, 16), UiKit.dp(act, 10));

        LinearLayout tabs = new LinearLayout(act);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER);
        final TextView[] tBtns = new TextView[3];
        final FrameLayout stage = new FrameLayout(act);
        stage.setBackground(UiKit.roundedRect(p.inputBg, p.border,
                UiKit.dp(act, 1), UiKit.dp(act, 14)));

        final Runnable renderSlot = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < 3; i++) {
                    boolean sel = (i == curSlot[0]);
                    boolean has = !imgs[i].isEmpty();
                    tBtns[i].setText(labels[i] + (has ? " \u25CF" : ""));
                    tBtns[i].setTextColor(sel
                            ? EnquiryViews.onAccentColor(p.accent)
                            : (has ? p.text : p.muted));
                    tBtns[i].setBackground(UiKit.roundedRect(
                            sel ? p.accent : p.inputBg,
                            sel ? 0 : p.border,
                            sel ? 0 : UiKit.dp(act, 1),
                            UiKit.dp(act, 999)));
                }
                stage.removeAllViews();
                Bitmap bmp = decodeCached(imgs[curSlot[0]]);
                if (bmp != null) {
                    ImageView iv = new ImageView(act);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    iv.setImageBitmap(bmp);
                    iv.setPadding(UiKit.dp(act, 6), UiKit.dp(act, 6),
                            UiKit.dp(act, 6), UiKit.dp(act, 6));
                    stage.addView(iv, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                } else {
                    TextView empty = new TextView(act);
                    empty.setText("No " + labels[curSlot[0]] + " photo added");
                    empty.setTextColor(p.muted);
                    empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                    empty.setGravity(Gravity.CENTER);
                    stage.addView(empty, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                }
            }
        };

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView tb = new TextView(act);
            tb.setGravity(Gravity.CENTER);
            tb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tb.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            tb.setPadding(UiKit.dp(act, 12), UiKit.dp(act, 6),
                    UiKit.dp(act, 12), UiKit.dp(act, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 2) lp.rightMargin = UiKit.dp(act, 6);
            tb.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    curSlot[0] = idx;
                    renderSlot.run();
                }
            });
            tBtns[i] = tb;
            tabs.addView(tb, lp);
        }
        root.addView(tabs, UiKit.fullWidthLp(act, 10));
        root.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(act, 290)));
        renderSlot.run();

        AlertDialog.Builder b = new AlertDialog.Builder(
                act, EnquiryDialogs.dialogTheme(p))
                .setTitle(title)
                .setView(root)
                .setPositiveButton("Close", null);
        if (onManagePhotos != null) {
            b.setNegativeButton("Manage Photos",
                    new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            onManagePhotos.run();
                        }
                    });
        }
        final AlertDialog dlg = b.create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dlg.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(p.accent);
                if (onManagePhotos != null) {
                    dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(p.text);
                }
            }
        });
        dlg.show();
    }

    private static boolean isDead(Activity act) {
        if (act == null || act.isFinishing()) return true;
        return android.os.Build.VERSION.SDK_INT >= 17 && act.isDestroyed();
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
