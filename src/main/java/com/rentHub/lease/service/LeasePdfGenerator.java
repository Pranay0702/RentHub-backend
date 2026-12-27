package com.rentHub.lease.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import com.rentHub.shared.exception.BadRequestException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public final class LeasePdfGenerator {

    private LeasePdfGenerator() {}

    public static byte[] toPdfBytes(String title, String body) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 11);

            document.add(new Paragraph(title, titleFont));
            document.add(new Paragraph(" "));
            for (String line : body.split("\n")) {
                document.add(new Paragraph(line, bodyFont));
            }

            document.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new BadRequestException("Could not generate lease PDF");
        }
    }
}
