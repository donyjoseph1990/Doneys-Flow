package com.doneysflow.app;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class XlsxImporter {
    private static final int MAX_ENTRY = 10 * 1024 * 1024;
    private static final int MAX_TOTAL = 20 * 1024 * 1024;

    public static class WorkbookData {
        public final Map<String, List<String[]>> sheets =
                new HashMap<String, List<String[]>>();

        public List<String[]> getSheet(String... names) {
            for (int i = 0; i < names.length; i++) {
                String k = names[i].trim().toLowerCase(Locale.US);
                if (sheets.containsKey(k)) return sheets.get(k);
            }
            return null;
        }
    }

    public static WorkbookData read(InputStream is) throws Exception {
        Map<String, byte[]> files = readZip(is);
        byte[] wbBytes = files.get("xl/workbook.xml");
        if (wbBytes == null) {
            throw new Exception("Invalid .xlsx file (missing workbook)");
        }
        Map<String, String> rels = new HashMap<String, String>();
        byte[] relBytes = files.get("xl/_rels/workbook.xml.rels");
        if (relBytes != null) parseRels(relBytes, rels);

        List<String> shared = new ArrayList<String>();
        byte[] ssBytes = files.get("xl/sharedstrings.xml");
        if (ssBytes != null) parseSharedStrings(ssBytes, shared);

        List<String[]> sheetMeta = parseWorkbook(wbBytes);
        WorkbookData out = new WorkbookData();
        for (int i = 0; i < sheetMeta.size(); i++) {
            String[] sm = sheetMeta.get(i);
            String name = sm[0].trim().toLowerCase(Locale.US);
            String target = rels.get(sm[1]);
            if (target == null) {
                target = "xl/worksheets/sheet" + (i + 1) + ".xml";
            }
            byte[] xml = files.get(target);
            if (xml != null) {
                out.sheets.put(name, parseSheet(xml, shared));
            }
        }
        return out;
    }

    private static Map<String, byte[]> readZip(InputStream is)
            throws Exception {
        Map<String, byte[]> out = new HashMap<String, byte[]>();
        ZipInputStream zis = new ZipInputStream(is);
        byte[] buf = new byte[4096];
        int total = 0;
        try {
            ZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
                if (ze.isDirectory()) { zis.closeEntry(); continue; }
                String key = ze.getName().replace('\\', '/');
                while (key.startsWith("/")) key = key.substring(1);
                key = key.toLowerCase(Locale.US);
                if (key.endsWith(".xml") || key.endsWith(".rels")) {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    int n, entryLen = 0;
                    while ((n = zis.read(buf)) != -1) {
                        entryLen += n;
                        total += n;
                        if (entryLen > MAX_ENTRY || total > MAX_TOTAL) {
                            throw new Exception("Excel file is too large");
                        }
                        baos.write(buf, 0, n);
                    }
                    out.put(key, baos.toByteArray());
                }
                zis.closeEntry();
            }
        } finally {
            try { zis.close(); } catch (Exception ignored) {}
        }
        return out;
    }

    private static void parseRels(byte[] data, Map<String, String> out)
            throws Exception {
        XmlPullParser p = Xml.newPullParser();
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        p.setInput(new ByteArrayInputStream(data), "UTF-8");
        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG
                    && "Relationship".equals(local(p.getName()))) {
                String id = attr(p, "Id");
                String tgt = attr(p, "Target");
                if (id != null && tgt != null) {
                    out.put(id, resolveTarget(tgt));
                }
            }
            ev = p.next();
        }
    }

    private static List<String[]> parseWorkbook(byte[] data)
            throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        XmlPullParser p = Xml.newPullParser();
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        p.setInput(new ByteArrayInputStream(data), "UTF-8");
        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG
                    && "sheet".equals(local(p.getName()))) {
                String name = attr(p, "name");
                String rid = attr(p, "id");
                if (name != null) out.add(new String[]{name, rid});
            }
            ev = p.next();
        }
        return out;
    }

    private static void parseSharedStrings(byte[] data, List<String> out)
            throws Exception {
        XmlPullParser p = Xml.newPullParser();
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        p.setInput(new ByteArrayInputStream(data), "UTF-8");
        StringBuilder sb = new StringBuilder();
        boolean inSi = false, inT = false, inRph = false;
        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                String tg = local(p.getName());
                if ("si".equals(tg)) { inSi = true; sb.setLength(0); }
                else if ("rPh".equals(tg)) inRph = true;
                else if ("t".equals(tg) && inSi && !inRph) inT = true;
            } else if (ev == XmlPullParser.TEXT) {
                if (inT) sb.append(p.getText());
            } else if (ev == XmlPullParser.END_TAG) {
                String tg = local(p.getName());
                if ("t".equals(tg)) inT = false;
                else if ("rPh".equals(tg)) inRph = false;
                else if ("si".equals(tg)) {
                    out.add(sb.toString()); inSi = false;
                }
            }
            ev = p.next();
        }
    }

    private static List<String[]> parseSheet(
            byte[] data, List<String> shared) throws Exception {
        List<String[]> rows = new ArrayList<String[]>();
        XmlPullParser p = Xml.newPullParser();
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        p.setInput(new ByteArrayInputStream(data), "UTF-8");
        Map<Integer, String> rowMap = new HashMap<Integer, String>();
        int maxCol = -1, curCol = -1, nextCol = 0;
        String curType = "";
        boolean inRow = false, inCell = false, inV = false;
        boolean inIs = false, inT = false, inRph = false;
        StringBuilder buf = new StringBuilder();
        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                String tg = local(p.getName());
                if ("row".equals(tg)) {
                    inRow = true; rowMap.clear();
                    maxCol = -1; nextCol = 0;
                } else if ("c".equals(tg) && inRow) {
                    inCell = true; buf.setLength(0);
                    String r = attr(p, "r");
                    int ci = colIdx(r);
                    curCol = ci >= 0 ? ci : nextCol;
                    nextCol = curCol + 1;
                    String tp = attr(p, "t");
                    curType = tp == null ? "" : tp;
                } else if ("v".equals(tg) && inCell) inV = true;
                else if ("is".equals(tg) && inCell) inIs = true;
                else if ("rPh".equals(tg) && inIs) inRph = true;
                else if ("t".equals(tg) && inIs && !inRph) inT = true;
            } else if (ev == XmlPullParser.TEXT) {
                if (inV || inT) buf.append(p.getText());
            } else if (ev == XmlPullParser.END_TAG) {
                String tg = local(p.getName());
                if ("v".equals(tg)) inV = false;
                else if ("t".equals(tg)) inT = false;
                else if ("rPh".equals(tg)) inRph = false;
                else if ("is".equals(tg)) inIs = false;
                else if ("c".equals(tg) && inCell) {
                    inCell = false;
                    String val = resolveCell(curType, buf.toString(), shared);
                    if (!val.isEmpty()) {
                        rowMap.put(curCol, val);
                        if (curCol > maxCol) maxCol = curCol;
                    }
                } else if ("row".equals(tg) && inRow) {
                    inRow = false;
                    if (maxCol >= 0) {
                        String[] arr = new String[maxCol + 1];
                        for (int i = 0; i <= maxCol; i++) {
                            String v = rowMap.get(i);
                            arr[i] = v == null ? "" : v;
                        }
                        rows.add(arr);
                    }
                }
            }
            ev = p.next();
        }
        return rows;
    }

    private static String resolveCell(
            String type, String raw, List<String> shared) {
        if ("s".equals(type)) {
            try {
                int idx = Integer.parseInt(raw.trim());
                return (idx >= 0 && idx < shared.size())
                        ? shared.get(idx).trim() : "";
            } catch (Exception e) { return ""; }
        }
        if ("b".equals(type)) {
            String t = raw.trim();
            return ("1".equals(t) || "true".equalsIgnoreCase(t))
                    ? "Yes" : "No";
        }
        if (type.isEmpty() || "n".equals(type)) {
            return cleanNum(raw).trim();
        }
        return raw.trim();
    }

    private static String cleanNum(String raw) {
        String t = raw == null ? "" : raw.trim();
        if (t.matches("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?")) {
            try {
                return new BigDecimal(t).stripTrailingZeros()
                        .toPlainString();
            } catch (Exception ignored) {}
        }
        return t;
    }

    public static String normalizeDate(String raw) {
        String t = raw == null ? "" : raw.trim();
        if (t.isEmpty()) return "";
        if (t.matches("\\d{4}-\\d{2}-\\d{2}.*")) return t.substring(0, 10);
        if (t.matches("\\d+(\\.\\d+)?")) {
            try {
                double d = Double.parseDouble(t);
                if (d >= 30000 && d <= 70000) {
                    Calendar c = Calendar.getInstance(
                            TimeZone.getTimeZone("UTC"));
                    c.set(1899, Calendar.DECEMBER, 30, 0, 0, 0);
                    c.set(Calendar.MILLISECOND, 0);
                    c.add(Calendar.DAY_OF_MONTH, (int) Math.floor(d));
                    SimpleDateFormat out = new SimpleDateFormat(
                            "yyyy-MM-dd", Locale.US);
                    out.setTimeZone(TimeZone.getTimeZone("UTC"));
                    return out.format(c.getTime());
                }
            } catch (Exception ignored) {}
        }
        String[] fmts = {
                "dd MMM yy", "dd MMM yyyy", "dd/MM/yyyy",
                "dd-MM-yyyy", "d/M/yyyy", "d-M-yyyy"
        };
        for (int i = 0; i < fmts.length; i++) {
            try {
                SimpleDateFormat sf = new SimpleDateFormat(fmts[i], Locale.US);
                sf.setLenient(false);
                Date dt = sf.parse(t);
                if (dt != null) {
                    return new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                            .format(dt);
                }
            } catch (Exception ignored) {}
        }
        return t;
    }

    private static String resolveTarget(String t) {
        String s = t == null ? "" : t.trim().replace('\\', '/');
        while (s.startsWith("/")) s = s.substring(1);
        if (s.toLowerCase(Locale.US).startsWith("xl/"))
            return s.toLowerCase(Locale.US);
        while (s.startsWith("../")) s = s.substring(3);
        if (s.toLowerCase(Locale.US).startsWith("xl/"))
            return s.toLowerCase(Locale.US);
        return ("xl/" + s).toLowerCase(Locale.US);
    }

    private static int colIdx(String ref) {
        if (ref == null) return -1;
        int col = 0;
        boolean any = false;
        for (int i = 0; i < ref.length(); i++) {
            char ch = ref.charAt(i);
            if (ch >= 'A' && ch <= 'Z') {
                col = col * 26 + (ch - 'A' + 1); any = true;
            } else if (ch >= 'a' && ch <= 'z') {
                col = col * 26 + (ch - 'a' + 1); any = true;
            } else break;
        }
        return any ? col - 1 : -1;
    }

    private static String local(String name) {
        if (name == null) return "";
        int i = name.indexOf(':');
        return i >= 0 ? name.substring(i + 1) : name;
    }

    private static String attr(XmlPullParser p, String key) {
        for (int i = 0; i < p.getAttributeCount(); i++) {
            String n = p.getAttributeName(i);
            if (key.equals(n) || key.equals(local(n))) {
                return p.getAttributeValue(i);
            }
        }
        return null;
    }
}
