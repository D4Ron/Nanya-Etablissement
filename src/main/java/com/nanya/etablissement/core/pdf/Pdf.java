package com.nanya.etablissement.core.pdf;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.function.Consumer;

/** Small helper over OpenPDF for report cards, receipts, certificates and transcripts. Light colours only. */
public final class Pdf {

    public static final Color INK = new Color(0x1f, 0x29, 0x37);
    public static final Color MUTED = new Color(0x6b, 0x72, 0x80);
    public static final Color HEAD = new Color(0xee, 0xf2, 0xf7);
    public static final Color LINE = new Color(0xd1, 0xd5, 0xdb);

    private final Document document;

    private Pdf(Document document) {
        this.document = document;
    }

    public static byte[] a4(Consumer<Pdf> content) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();
        content.accept(new Pdf(document));
        document.close();
        return out.toByteArray();
    }

    public static Font font(float size, boolean bold, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, "Cp1252", false, size, bold ? Font.BOLD : Font.NORMAL, color);
    }

    public Pdf text(String text, float size, boolean bold, int align) {
        Paragraph p = new Paragraph(text == null ? "" : text, font(size, bold, INK));
        p.setAlignment(align);
        p.setSpacingAfter(2);
        add(p);
        return this;
    }

    public Pdf title(String text) {
        Paragraph p = new Paragraph(text, font(15, true, INK));
        p.setAlignment(Element.ALIGN_CENTER);
        p.setSpacingBefore(6);
        p.setSpacingAfter(8);
        add(p);
        return this;
    }

    public Pdf muted(String text) {
        Paragraph p = new Paragraph(text == null ? "" : text, font(8.5f, false, MUTED));
        add(p);
        return this;
    }

    public Pdf space() {
        add(new Paragraph(" ", font(6, false, INK)));
        return this;
    }

    /** First row is the header. widths are relative. */
    public Pdf table(float[] widths, List<List<String>> rows) {
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        for (int r = 0; r < rows.size(); r++) {
            for (String value : rows.get(r)) {
                PdfPCell cell = new PdfPCell(new Phrase(value == null ? "" : value, font(r == 0 ? 8.5f : 9, r == 0, INK)));
                cell.setBorderColor(LINE);
                cell.setPadding(4);
                if (r == 0) {
                    cell.setBackgroundColor(HEAD);
                }
                table.addCell(cell);
            }
        }
        add(table);
        return this;
    }

    private void add(Element element) {
        try {
            document.add(element);
        } catch (DocumentException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String num(java.math.BigDecimal value) {
        return value == null ? "—" : value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }
}
