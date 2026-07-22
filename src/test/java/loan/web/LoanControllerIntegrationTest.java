package loan.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import loan.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

/**
 * End-to-end happy path through the real controller + service + mapper + exporters + repository
 * (Testcontainers Postgres): create → read → list → schedule (JSON/CSV/PDF) → update → simulate → delete.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class LoanControllerIntegrationTest {

    private static final Pattern ID = Pattern.compile("\"id\":(\\d+)");

    @Value("${local.server.port}") private int port;

    @Test
    void fullLifecycle() {
        ResponseEntity<String> created = exchange(HttpMethod.POST, "/api/loans", """
                {"loanType":"MORTGAGE","amount":200000,"term":30,"termUnit":"YEARS",
                 "annualInterestRate":4.5,"scheduleType":"ANNUITY","startDate":"2026-09-01"}""");
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        long id = extractId(created.getBody());

        // read one + list
        assertThat(exchange(HttpMethod.GET, "/api/loans/" + id, null).getStatusCode().value()).isEqualTo(200);
        ResponseEntity<String> list = exchange(HttpMethod.GET, "/api/loans", null);
        assertThat(list.getStatusCode().value()).isEqualTo(200);
        assertThat(list.getBody()).contains("\"content\"", "\"page\"");

        // schedule in each format
        ResponseEntity<String> json = exchange(HttpMethod.GET, "/api/loans/" + id + "/schedule", null);
        assertThat(json.getStatusCode().value()).isEqualTo(200);
        assertThat(json.getBody()).contains("\"entries\"", "\"totalInterest\"");

        ResponseEntity<String> csv = exchange(HttpMethod.GET, "/api/loans/" + id + "/schedule?format=csv", null);
        assertThat(Objects.requireNonNull(csv.getHeaders().getContentType()).toString()).startsWith("text/csv");
        assertThat(csv.getBody()).startsWith("period,dueDate");

        ResponseEntity<String> pdf = exchange(HttpMethod.GET, "/api/loans/" + id + "/schedule?format=pdf", null);
        assertThat(pdf.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);

        // update recomputes the term
        ResponseEntity<String> updated = exchange(HttpMethod.PUT, "/api/loans/" + id, """
                {"loanType":"MORTGAGE","amount":250000,"term":25,"termUnit":"YEARS",
                 "annualInterestRate":3.9,"scheduleType":"EQUAL_PRINCIPAL"}""");
        assertThat(updated.getStatusCode().value()).isEqualTo(200);
        assertThat(updated.getBody()).contains("\"termMonths\":300");

        // simulate: computed, not persisted (loanId null)
        ResponseEntity<String> sim = exchange(HttpMethod.POST, "/api/loans/simulate", """
                {"loanType":"CAR","amount":20000,"term":48,"termUnit":"MONTHS",
                 "annualInterestRate":6.9,"scheduleType":"BULLET"}""");
        assertThat(sim.getStatusCode().value()).isEqualTo(200);
        assertThat(sim.getBody()).contains("\"loanId\":null");

        // delete then confirm gone
        assertThat(exchange(HttpMethod.DELETE, "/api/loans/" + id, null).getStatusCode().value()).isEqualTo(204);
        assertThat(exchange(HttpMethod.GET, "/api/loans/" + id, null).getStatusCode().value()).isEqualTo(404);
    }

    private static long extractId(String body) {
        Matcher m = ID.matcher(body);
        assertThat(m.find()).isTrue();
        return Long.parseLong(m.group(1));
    }

    /** Issue a request and capture the response without throwing on non-2xx. */
    private ResponseEntity<String> exchange(HttpMethod method, String path, String json) {
        RestClient.RequestBodySpec spec = RestClient.create()
                .method(method)
                .uri("http://localhost:" + port + path);
        if (json != null) {
            spec = spec.contentType(MediaType.APPLICATION_JSON);
            spec.body(json);
        }
        return spec.exchange((_, response) -> {
            byte[] bytes = response.getBody().readAllBytes();
            return ResponseEntity.status(response.getStatusCode())
                    .headers(response.getHeaders())
                    .body(bytes.length == 0 ? "" : new String(bytes, StandardCharsets.UTF_8));
        });
    }
}
