package com.nanya.etablissement.access;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.nanya.etablissement.core.pdf.Pdf;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Badge cards to print on A4 and cut: ID-1 size (85.6 x 54 mm), two columns, five rows. Each card
 * carries the establishment, the pupil's name, matricule, class and year, and a QR code of the badge
 * code. Any QR reader works: phone camera, handheld scanner, vision device at a gate.
 */
public final class BadgeCards {

    public record Card(String establishment, String student, String matricule, String className, String year, String code) {
    }

    private static final float MM = 72f / 25.4f;
    private static final Color NAVY = new Color(0x16, 0x38, 0x5e);

    private BadgeCards() {
    }

    public static byte[] pdf(List<Card> cards) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 12 * MM, 12 * MM, 13 * MM, 13 * MM);
        PdfWriter.getInstance(document, out);
        document.open();
        PdfPTable grid = new PdfPTable(2);
        grid.setTotalWidth(new float[]{85.6f * MM, 85.6f * MM});
        grid.setLockedWidth(true);
        try {
            for (Card c : cards) {
                grid.addCell(card(c));
            }
            if (cards.size() % 2 == 1) {
                PdfPCell empty = new PdfPCell();
                empty.setBorder(Rectangle.NO_BORDER);
                empty.setFixedHeight(54 * MM);
                grid.addCell(empty);
            }
            if (cards.isEmpty()) {
                document.add(new Paragraph("Aucun badge actif à imprimer.", Pdf.font(11, false, Pdf.INK)));
            } else {
                document.add(grid);
            }
        } catch (DocumentException | IOException | WriterException e) {
            throw new IllegalStateException("Impression des badges impossible", e);
        }
        document.close();
        return out.toByteArray();
    }

    private static PdfPCell card(Card c) throws IOException, WriterException, BadElementException {
        PdfPTable inner = new PdfPTable(new float[]{50f, 35.6f});
        inner.setWidthPercentage(100);

        PdfPCell left = new PdfPCell();
        left.setBorder(Rectangle.NO_BORDER);
        left.setPadding(2 * MM);
        left.addElement(line(c.establishment(), 7.5f, true, NAVY));
        left.addElement(line("CARTE D'ÉLÈVE", 6f, false, Pdf.MUTED));
        Paragraph name = line(c.student(), 11f, true, Pdf.INK);
        name.setSpacingBefore(3 * MM);
        left.addElement(name);
        left.addElement(line("Matricule " + c.matricule(), 8f, false, Pdf.INK));
        if (c.className() != null) {
            left.addElement(line(c.className(), 8f, false, Pdf.INK));
        }
        if (c.year() != null) {
            left.addElement(line("Année " + c.year(), 7f, false, Pdf.MUTED));
        }
        inner.addCell(left);

        Image qr = Image.getInstance(qr(c.code()), null);
        qr.scaleAbsolute(30 * MM, 30 * MM);
        PdfPCell right = new PdfPCell();
        right.setBorder(Rectangle.NO_BORDER);
        right.setPadding(1.5f * MM);
        right.addElement(qr);
        Paragraph code = line(c.code(), 5.5f, false, Pdf.MUTED);
        code.setAlignment(Element.ALIGN_CENTER);
        right.addElement(code);
        inner.addCell(right);

        PdfPCell cell = new PdfPCell(inner);
        cell.setFixedHeight(54 * MM);
        cell.setBorderColor(Pdf.LINE);
        cell.setBorderWidth(0.5f);
        cell.setPadding(1.5f * MM);
        return cell;
    }

    private static Paragraph line(String text, float size, boolean bold, Color color) {
        Paragraph p = new Paragraph(text == null ? "" : text, Pdf.font(size, bold, color));
        p.setLeading(size * 1.25f);
        return p;
    }

    private static BufferedImage qr(String text) throws WriterException {
        BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 300, 300,
                Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 1));
        BufferedImage img = new BufferedImage(m.getWidth(), m.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < m.getWidth(); x++) {
            for (int y = 0; y < m.getHeight(); y++) {
                img.setRGB(x, y, m.get(x, y) ? 0x000000 : 0xFFFFFF);
            }
        }
        return img;
    }
}
