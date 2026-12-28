package com.doneysflow.app;

import android.content.Context;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class XlsxExporter {
    public static final String MIME =
            "application/vnd.openxmlformats-officedocument"
            + ".spreadsheetml.sheet";

    public static class SheetData {
        public final String name;
        public final String[] headers;
        public final List<String[]> rows;

        public SheetData(String name, String[] headers,
                         List<String[]> rows) {
            this.name = cleanSheetName(name);
            this.headers = headers;
            this.rows = rows;
        }
    }

    public static byte[] build(List<SheetData> sheets)
            throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ZipOutputStream zos = new ZipOutputStream(baos);
        put(zos, "[Content_Types].xml", contentTypes(sheets.size()));
        put(zos, "_rels/.rels", rootRels());
        put(zos, "xl/workbook.xml", workbookXml(sheets));
        put(zos, "xl/_rels/workbook.xml.rels", wbRels(sheets.size()));
        put(zos, "xl/styles.xml", stylesXml());
        for (int i = 0; i < sheets.size(); i++) {
            put(zos, "xl/worksheets/sheet" + (i + 1) + ".xml",
                    sheetXml(sheets.get(i)));
        }
        zos.close();
        return baos.toByteArray();
    }

    public static boolean writeToUri(
            Context ctx, Uri uri, byte[] bytes) {
        if (ctx == null || uri == null || bytes == null) return false;
        OutputStream os = null;
        try {
            os = ctx.getContentResolver().openOutputStream(uri);
            if (os == null) return false;
            os.write(bytes);
            os.flush();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (os != null) {
                try { os.close(); } catch (Exception ignored) {}
            }
        }
    }

    private static void put(ZipOutputStream zos, String name, String s)
            throws Exception {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(s.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String contentTypes(int n) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        sb.append("<Types xmlns=\"http://schemas.openxmlformats.org"
                + "/package/2006/content-types\">");
        sb.append("<Default Extension=\"rels\" ContentType="
                + "\"application/vnd.openxmlformats-package"
                + ".relationships+xml\"/>");
        sb.append("<Default Extension=\"xml\" "
                + "ContentType=\"application/xml\"/>");
        sb.append("<Override PartName=\"/xl/workbook.xml\" "
                + "ContentType=\"application/vnd.openxmlformats-"
                + "officedocument.spreadsheetml.sheet.main+xml\"/>");
        sb.append("<Override PartName=\"/xl/styles.xml\" "
                + "ContentType=\"application/vnd.openxmlformats-"
                + "officedocument.spreadsheetml.styles+xml\"/>");
        for (int i = 1; i <= n; i++) {
            sb.append("<Override PartName=\"/xl/worksheets/sheet")
                    .append(i).append(".xml\" ContentType="
                    + "\"application/vnd.openxmlformats-officedocument"
                    + ".spreadsheetml.worksheet+xml\"/>");
        }
        sb.append("</Types>");
        return sb.toString();
    }

    private static String rootRels() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats"
                + ".org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas."
                + "openxmlformats.org/officeDocument/2006/relationships"
                + "/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
    }

    private static String workbookXml(List<SheetData> sheets) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        sb.append("<workbook xmlns=\"http://schemas.openxmlformats"
                + ".org/spreadsheetml/2006/main\" xmlns:r=\"http://"
                + "schemas.openxmlformats.org/officeDocument/2006"
                + "/relationships\"><sheets>");
        for (int i = 0; i < sheets.size(); i++) {
            sb.append("<sheet name=\"").append(esc(sheets.get(i).name))
                    .append("\" sheetId=\"").append(i + 1)
                    .append("\" r:id=\"rId").append(i + 1)
                    .append("\"/>");
        }
        sb.append("</sheets></workbook>");
        return sb.toString();
    }

    private static String wbRels(int n) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        sb.append("<Relationships xmlns=\"http://schemas.openxmlformats"
                + ".org/package/2006/relationships\">");
        for (int i = 1; i <= n; i++) {
            sb.append("<Relationship Id=\"rId").append(i)
                    .append("\" Type=\"http://schemas.openxmlformats"
                    + ".org/officeDocument/2006/relationships/worksheet"
                    + "\" Target=\"worksheets/sheet").append(i)
                    .append(".xml\"/>");
        }
        sb.append("<Relationship Id=\"rId").append(n + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org"
                + "/officeDocument/2006/relationships/styles\" "
                + "Target=\"styles.xml\"/></Relationships>");
        return sb.toString();
    }

    private static String stylesXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats"
                + ".org/spreadsheetml/2006/main\">"
                + "<fonts count=\"2\">"
                + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/>"
                + "<name val=\"Calibri\"/></font></fonts>"
                + "<fills count=\"3\">"
                + "<fill><patternFill patternType=\"none\"/></fill>"
                + "<fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\">"
                + "<fgColor rgb=\"FF0284C7\"/>"
                + "<bgColor indexed=\"64\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"2\">"
                + "<border><left/><right/><top/><bottom/><diagonal/>"
                + "</border><border>"
                + "<left style=\"thin\"><color rgb=\"FFCBD5E1\"/></left>"
                + "<right style=\"thin\"><color rgb=\"FFCBD5E1\"/></right>"
                + "<top style=\"thin\"><color rgb=\"FFCBD5E1\"/></top>"
                + "<bottom style=\"thin\"><color rgb=\"FFCBD5E1\"/>"
                + "</bottom><diagonal/></border></borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" "
                + "fontId=\"0\" fillId=\"0\" borderId=\"0\"/>"
                + "</cellStyleXfs>"
                + "<cellXfs count=\"2\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" "
                + "borderId=\"1\" xfId=\"0\" applyBorder=\"1\" "
                + "applyAlignment=\"1\"><alignment vertical=\"top\" "
                + "wrapText=\"1\"/></xf>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" "
                + "borderId=\"1\" xfId=\"0\" applyFont=\"1\" "
                + "applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">"
                + "<alignment vertical=\"center\" wrapText=\"1\"/></xf>"
                + "</cellXfs>"
                + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" "
                + "xfId=\"0\" builtinId=\"0\"/></cellStyles>"
                + "</styleSheet>";
    }

    private static String sheetXml(SheetData sd) {
        int cols = sd.headers.length;
        int[] widths = new int[cols];
        for (int c = 0; c < cols; c++) {
            widths[c] = sd.headers[c] == null ? 10
                    : sd.headers[c].length() + 4;
        }
        int limit = Math.min(sd.rows.size(), 200);
        for (int r = 0; r < limit; r++) {
            String[] row = sd.rows.get(r);
            for (int c = 0; c < cols && c < row.length; c++) {
                int len = row[c] == null ? 0 : row[c].length() + 3;
                if (len > widths[c]) widths[c] = len;
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats"
                + ".org/spreadsheetml/2006/main\">");
        sb.append("<sheetViews><sheetView workbookViewId=\"0\">"
                + "<pane ySplit=\"1\" topLeftCell=\"A2\" "
                + "activePane=\"bottomLeft\" state=\"frozen\"/>"
                + "</sheetView></sheetViews><cols>");
        for (int c = 0; c < cols; c++) {
            int w = Math.max(10, Math.min(44, widths[c]));
            sb.append("<col min=\"").append(c + 1).append("\" max=\"")
                    .append(c + 1).append("\" width=\"").append(w)
                    .append("\" customWidth=\"1\"/>");
        }
        sb.append("</cols><sheetData>");
        appendRow(sb, 1, sd.headers, 1);
        for (int r = 0; r < sd.rows.size(); r++) {
            appendRow(sb, r + 2, sd.rows.get(r), 0);
        }
        String lastCol = colName(Math.max(0, cols - 1));
        int lastRow = sd.rows.size() + 1;
        sb.append("</sheetData><autoFilter ref=\"A1:")
                .append(lastCol).append(lastRow)
                .append("\"/></worksheet>");
        return sb.toString();
    }

    private static void appendRow(
            StringBuilder sb, int rowNum, String[] vals, int styleId) {
        sb.append("<row r=\"").append(rowNum).append("\">");
        for (int c = 0; c < vals.length; c++) {
            String ref = colName(c) + rowNum;
            sb.append("<c r=\"").append(ref).append("\" s=\"")
                    .append(styleId).append("\" t=\"inlineStr\">"
                    + "<is><t xml:space=\"preserve\">")
                    .append(esc(vals[c])).append("</t></is></c>");
        }
        sb.append("</row>");
    }

    public static String colName(int idx0) {
        StringBuilder sb = new StringBuilder();
        int n = idx0 + 1;
        while (n > 0) {
            int rem = (n - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    public static String cleanSheetName(String s) {
        String t = s == null ? "Sheet" : s.trim();
        t = t.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        if (t.isEmpty()) t = "Sheet";
        return t.length() > 31 ? t.substring(0, 31) : t;
    }

    private static String esc(String s) {
        if (s == null || s.isEmpty()) return "";
        String norm = s.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder sb = new StringBuilder(norm.length() + 8);
        for (int i = 0; i < norm.length(); i++) {
            char ch = norm.charAt(i);
            if (ch < 0x20 && ch != '\t' && ch != '\n') continue;
            if (ch == '&') sb.append("&amp;");
            else if (ch == '<') sb.append("&lt;");
            else if (ch == '>') sb.append("&gt;");
            else if (ch == '"') sb.append("&quot;");
            else if (ch == '\'') sb.append("&apos;");
            else sb.append(ch);
        }
        return sb.toString();
    }
}
