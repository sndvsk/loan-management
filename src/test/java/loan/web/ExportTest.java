package loan.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import loan.domain.Loan;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.schedule.RepaymentSchedule;
import loan.schedule.impl.AnnuityScheduleGenerator;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** The export layer: format parsing, CSV/PDF rendering, and the {@link ScheduleExporter} dispatch. */
class ExportTest {

    // a small real schedule (10k @ 6% / 12mo, anchored to 2026-01-01 -> first due 2026-02-01)
    private final RepaymentSchedule schedule = new AnnuityScheduleGenerator().generate(
            Loan.builder().id(1L).loanType(LoanType.CONSUMER).amount(new BigDecimal("10000")).termMonths(12)
                    .annualInterestRate(new BigDecimal("6.0")).scheduleType(RepaymentScheduleType.ANNUITY)
                    .startDate(LocalDate.of(2026, 1, 1)).build());

    @Test
    void converter_isCaseInsensitive_andRejectsUnknown() {
        ExportFormatConverter c = new ExportFormatConverter();
        assertThat(c.convert("json")).isEqualTo(ExportFormat.JSON);
        assertThat(c.convert("CSV")).isEqualTo(ExportFormat.CSV);
        assertThat(c.convert(" Pdf ")).isEqualTo(ExportFormat.PDF);
        assertThatThrownBy(() -> c.convert("xml")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void csv_hasHeaderThenOneRowPerEntry() {
        String[] lines = CsvExporter.toCsv(schedule).strip().split("\n");
        assertThat(lines[0]).isEqualTo("period,dueDate,payment,principal,interest,remainingBalance");
        assertThat(lines).hasSize(1 + schedule.entries().size());
        assertThat(lines[1]).startsWith("1,2026-02-01,");
    }

    @Test
    void pdf_isNonEmptyAndWellFormed() {
        byte[] pdf = PdfExporter.toPdf(schedule);
        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    @Test
    void pdf_wrapsOpenPdfDocumentExceptionAsIllegalState() {
        // OpenPDF's DocumentException is a checked exception the renderer can't produce with valid
        // input; mock the writer to throw it and verify our defensive wrapping.
        try (MockedStatic<PdfWriter> writer = mockStatic(PdfWriter.class)) {
            writer.when(() -> PdfWriter.getInstance(any(Document.class), any(OutputStream.class)))
                    .thenThrow(new DocumentException("render failed"));

            assertThatThrownBy(() -> PdfExporter.toPdf(schedule))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Failed to render schedule PDF")
                    .hasCauseInstanceOf(DocumentException.class);
        }
    }

    @Test
    void render_json_returnsScheduleAsBody_noAttachment() {
        ResponseEntity<?> r = ScheduleExporter.render(schedule, ExportFormat.JSON, "loan-1");
        assertThat(r.getStatusCode().value()).isEqualTo(200);
        assertThat(r.getBody()).isSameAs(schedule);
        assertThat(r.getHeaders().getContentDisposition().getFilename()).isNull();
    }

    @Test
    void render_csv_returnsFileDownload() {
        ResponseEntity<?> r = ScheduleExporter.render(schedule, ExportFormat.CSV, "loan-1");
        assertThat(r.getHeaders().getContentType()).isNotNull();
        assertThat(r.getHeaders().getContentType().toString()).startsWith("text/csv");
        assertThat(r.getHeaders().getContentDisposition().getFilename()).isEqualTo("loan-1-schedule.csv");
        assertThat(r.getBody()).isInstanceOf(String.class);
    }

    @Test
    void render_pdf_returnsFileDownload() {
        ResponseEntity<?> r = ScheduleExporter.render(schedule, ExportFormat.PDF, "loan-1");
        assertThat(r.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(r.getHeaders().getContentDisposition().getFilename()).isEqualTo("loan-1-schedule.pdf");
        assertThat(r.getBody()).isInstanceOf(byte[].class);
    }
}
