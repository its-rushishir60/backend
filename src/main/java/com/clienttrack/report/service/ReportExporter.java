package com.clienttrack.report.service;

import com.clienttrack.report.dto.Report;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.List;

/** Money is in rupees; the column heading says INR because the built-in PDF fonts have no rupee sign. */
@Component
public class ReportExporter {

    public byte[] xlsx(Report report) {
        try (Workbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = book.createSheet("Report");
            Font bold = book.createFont();
            bold.setBold(true);
            CellStyle heading = book.createCellStyle();
            heading.setFont(bold);
            CellStyle money = book.createCellStyle();
            money.setDataFormat(book.createDataFormat().getFormat("#,##0.00"));

            int r = 0;
            write(sheet.createRow(r++), List.of(report.title()), heading, money);
            write(sheet.createRow(r++), List.of("Period: " + report.period() + ". Amounts in INR."), null, money);
            for (Report.Figure f : report.summary()) {
                write(sheet.createRow(r++), List.of(f.label(), f.value()), null, money);
            }
            r++;
            write(sheet.createRow(r++), List.copyOf(report.columns()), heading, money);
            for (List<Object> row : report.rows()) {
                write(sheet.createRow(r++), row, null, money);
            }
            for (int c = 0; c < Math.max(2, report.columns().size()); c++) {
                sheet.setColumnWidth(c, 22 * 256);
            }
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Text is written as a string value, never as a formula. */
    private static void write(Row row, List<?> values, CellStyle style, CellStyle money) {
        for (int i = 0; i < values.size(); i++) {
            var cell = row.createCell(i);
            Object value = values.get(i);
            if (value instanceof BigDecimal amount) {
                cell.setCellValue(amount.doubleValue());
                cell.setCellStyle(money);
            } else if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                cell.setCellValue(String.valueOf(value));
                if (style != null) cell.setCellStyle(style);
            }
        }
    }

    public byte[] pdf(Report report) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate(), 30, 30, 30, 30);
        PdfWriter.getInstance(document, out);
        document.open();
        var title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15);
        var bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
        var plain = FontFactory.getFont(FontFactory.HELVETICA, 9);
        document.add(new Paragraph(report.title(), title));
        document.add(new Paragraph("Period: " + report.period() + ". Amounts in INR.", plain));
        for (Report.Figure f : report.summary()) {
            document.add(new Paragraph(f.label() + ": " + text(f.value()), plain));
        }
        PdfPTable table = new PdfPTable(report.columns().size());
        table.setWidthPercentage(100);
        table.setSpacingBefore(10);
        table.setHeaderRows(1);
        report.columns().forEach(c -> table.addCell(new PdfPCell(new Phrase(c, bold))));
        for (List<Object> row : report.rows()) {
            for (Object value : row) {
                PdfPCell cell = new PdfPCell(new Phrase(text(value), plain));
                if (value instanceof Number) cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
                table.addCell(cell);
            }
        }
        if (report.rows().isEmpty()) {
            document.add(new Paragraph("No records in this period.", plain));
        } else {
            document.add(table);
        }
        document.close();
        return out.toByteArray();
    }

    private static String text(Object value) {
        return value instanceof BigDecimal amount ? String.format("%,.2f", amount) : String.valueOf(value);
    }
}
