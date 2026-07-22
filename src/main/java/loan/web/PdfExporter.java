package loan.web;

import java.io.ByteArrayOutputStream;
import loan.schedule.RepaymentSchedule;
import loan.schedule.ScheduleEntry;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

/** Renders a repayment schedule as a one-table PDF (OpenPDF, built-in fonts only). */
final class PdfExporter {

    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14);
    private static final Font HEAD  = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
    private static final Font BODY  = FontFactory.getFont(FontFactory.HELVETICA, 9);
    private static final String[] COLUMNS =
            {"Period", "Due date", "Payment", "Principal", "Interest", "Balance"};

    static byte[] toPdf(RepaymentSchedule s) {
        Document doc = new Document(PageSize.A4.rotate(), 36, 36, 42, 36);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            doc.add(new Paragraph("Repayment schedule — " + s.type(), TITLE));
            doc.add(new Paragraph("Principal: %s    Total interest: %s    Total paid: %s"
                    .formatted(s.principal(), s.totalInterest(), s.totalPaid())));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(COLUMNS.length);
            table.setWidthPercentage(100);
            for (String col : COLUMNS) {
                table.addCell(cell(col, HEAD, Element.ALIGN_CENTER));
            }
            for (ScheduleEntry e : s.entries()) {
                table.addCell(cell(String.valueOf(e.period()), BODY, Element.ALIGN_CENTER));
                table.addCell(cell(String.valueOf(e.dueDate()), BODY, Element.ALIGN_CENTER));
                table.addCell(cell(e.payment().toPlainString(), BODY, Element.ALIGN_RIGHT));
                table.addCell(cell(e.principal().toPlainString(), BODY, Element.ALIGN_RIGHT));
                table.addCell(cell(e.interest().toPlainString(), BODY, Element.ALIGN_RIGHT));
                table.addCell(cell(e.remainingBalance().toPlainString(), BODY, Element.ALIGN_RIGHT));
            }
            doc.add(table);
            doc.close();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Failed to render schedule PDF", ex);
        }
        return out.toByteArray();
    }

    private static PdfPCell cell(String text, Font font, int alignment) {
        PdfPCell c = new PdfPCell(new Phrase(text, font));
        c.setHorizontalAlignment(alignment);
        c.setPadding(4f);
        return c;
    }

    private PdfExporter() {}
}
