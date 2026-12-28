package com.doneysflow.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

public class PdfShareProvider extends ContentProvider {
    public static final String AUTHORITY = "com.doneysflow.app.pdfprovider";

    public static File getShareDir(Context ctx) {
        File dir = new File(ctx.getCacheDir(), "shared_pdfs");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static Uri uriForFile(String fileName) {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath(fileName)
                .build();
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        if (getContext() == null || uri == null) {
            throw new FileNotFoundException("Invalid URI");
        }
        String name = uri.getLastPathSegment();
        if (name == null || name.trim().isEmpty()
                || name.contains("..") || name.contains("/")) {
            throw new FileNotFoundException("Invalid file name");
        }
        File dir = getShareDir(getContext());
        File target = new File(dir, name);
        try {
            String dirPath = dir.getCanonicalPath();
            String tgtPath = target.getCanonicalPath();
            if (!tgtPath.startsWith(dirPath + File.separator)) {
                throw new FileNotFoundException("Access denied");
            }
        } catch (FileNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new FileNotFoundException("Path error");
        }
        if (!target.isFile()) throw new FileNotFoundException("Not found");
        return target;
    }

    @Override public boolean onCreate() { return true; }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        try {
            File f = resolve(uri);
            String[] cols = projection != null ? projection : new String[]{
                    OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE
            };
            MatrixCursor mc = new MatrixCursor(cols, 1);
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i]))
                    row[i] = f.getName();
                else if (OpenableColumns.SIZE.equals(cols[i]))
                    row[i] = Long.valueOf(f.length());
            }
            mc.addRow(row);
            return mc;
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public String getType(Uri uri) {
        return "application/pdf";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        return ParcelFileDescriptor.open(
                resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) {
        return 0;
    }
}
