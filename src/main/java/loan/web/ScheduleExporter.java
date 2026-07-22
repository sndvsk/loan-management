package loan.web;

import java.nio.charset.StandardCharsets;
import loan.schedule.RepaymentSchedule;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Renders a schedule in the requested {@link ExportFormat}: JSON body, or a CSV/PDF download. */
final class ScheduleExporter {

    private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    static ResponseEntity<?> render(RepaymentSchedule schedule, ExportFormat format, String baseName) {
        return switch (format) {
            case JSON -> ResponseEntity.ok(schedule);
            case CSV  -> download(TEXT_CSV, baseName, "csv", CsvExporter.toCsv(schedule));
            case PDF  -> download(MediaType.APPLICATION_PDF, baseName, "pdf", PdfExporter.toPdf(schedule));
        };
    }

    private static ResponseEntity<?> download(MediaType type, String baseName, String ext, Object body) {
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(baseName + "-schedule." + ext).build().toString())
                .body(body);
    }

    private ScheduleExporter() {}
}
