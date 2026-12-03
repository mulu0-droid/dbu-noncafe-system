package com.dbu.noncafe.report;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Excel (Apache POI) and printable PDF (OpenPDF) built from the SAME ReportTable.
 * Notes: no autoSizeColumn (needs AWT fonts, fails on minimal servers); cells that start with = + - @ are neutralised
 * against spreadsheet formula injection; the PDF uses the built-in Latin font, so Ethiopic (Amharic) letters in a
 * name would NOT render in the PDF (embed an Ethiopic TTF font if real data needs it).
 */
public final class ReportExporters {
    private ReportExporters() {}

    public static byte[] xlsx(String sheetName, List<String> meta, ReportTable table) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(sheetName);
            org.apache.poi.ss.usermodel.Font bold = wb.createFont();
            bold.setBold(true);
            CellStyle head = wb.createCellStyle();
            head.setFont(bold);
            int r = 0;
            for (String m : meta) {
                sheet.createRow(r++).createCell(0).setCellValue(safe(m));
            }
            r++; // blank line
            Row header = sheet.createRow(r++);
            for (int c = 0; c < table.headers().size(); c++) {
                var cell = header.createCell(c);
                cell.setCellValue(safe(table.headers().get(c)));
                cell.setCellStyle(head);
                sheet.setColumnWidth(c, 24 * 256);
            }
            for (List<String> rowValues : table.rows()) {
                Row row = sheet.createRow(r++);
                for (int c = 0; c < rowValues.size(); c++) {
                    row.createCell(c).setCellValue(safe(rowValues.get(c)));
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not build the Excel report", e);
        }
    }

    public static byte[] pdf(String title, List<String> meta, ReportTable table) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 32, 32);
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font h1 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14);
            Font small = FontFactory.getFont(FontFactory.HELVETICA, 8);
            Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);
            doc.add(new Paragraph(title, h1));
            for (String m : meta) {
                doc.add(new Paragraph(m, small));
            }
            doc.add(new Paragraph(" "));
            PdfPTable t = new PdfPTable(table.headers().size());
            t.setWidthPercentage(100);
            t.setHeaderRows(1);
            for (String h : table.headers()) {
                PdfPCell cell = new PdfPCell(new Phrase(h, bold));
                cell.setBackgroundColor(java.awt.Color.LIGHT_GRAY);
                t.addCell(cell);
            }
            for (List<String> row : table.rows()) {
                for (String v : row) {
                    t.addCell(new PdfPCell(new Phrase(v == null ? "" : v, small)));
                }
            }
            doc.add(t);
            doc.close();
            return out.toByteArray();
        } catch (IOException | DocumentException e) {
            throw new IllegalStateException("Could not build the PDF report", e);
        }
    }

    static String safe(String v) {
        if (v == null) {
            return "";
        }
        return !v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0 ? "'" + v : v;
    }
}
