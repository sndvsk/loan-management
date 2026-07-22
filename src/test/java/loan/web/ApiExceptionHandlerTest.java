package loan.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;

import java.nio.charset.StandardCharsets;
import loan.TestcontainersConfiguration;
import loan.service.LoanService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;

/**
 * Web error-mapping tests: bad input and concurrency conflicts must come back as clear
 * {@link org.springframework.http.ProblemDetail} responses, with messages from the real
 * {@link loan.config.LoanMessages} (application.yml). Full-stack ({@code RANDOM_PORT}) so it
 * exercises real Jackson 3 deserialization + the handler; runs against a Testcontainers Postgres
 * like the other integration tests. The service is mocked so a conflict can be triggered
 * deterministically (the bad-input paths fail before the service is ever reached).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ApiExceptionHandlerTest {

    @Value("${local.server.port}") private int port;
    @MockitoBean private LoanService service;

    private static final String VALID_BODY = """
            {"loanType":"MORTGAGE","amount":250000,"term":30,"termUnit":"YEARS",
             "annualInterestRate":4.5,"scheduleType":"ANNUITY"}""";

    @Test
    void badLoanTypeEnum_namesFieldAndListsAllowedValues() {
        ResponseEntity<String> r = post("/api/loans", """
                {"loanType":"MORTGAG","amount":250000,"term":30,"termUnit":"YEARS",
                 "annualInterestRate":4.5,"scheduleType":"ANNUITY"}""");
        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody())
                .contains("Invalid value 'MORTGAG' for 'loanType'")
                .contains("CONSUMER", "CAR", "MORTGAGE", "STUDENT", "OTHER");
    }

    @Test
    void badScheduleTypeEnum_isReported() {
        ResponseEntity<String> r = post("/api/loans", """
                {"loanType":"CAR","amount":20000,"term":48,"termUnit":"MONTHS",
                 "annualInterestRate":6.9,"scheduleType":"BALLOON"}""");
        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody())
                .contains("Invalid value 'BALLOON' for 'scheduleType'")
                .contains("ANNUITY", "EQUAL_PRINCIPAL", "BULLET");
    }

    @Test
    void badTermUnitEnum_onSimulate_isReported() {
        ResponseEntity<String> r = post("/api/loans/simulate", """
                {"loanType":"CAR","amount":20000,"term":48,"termUnit":"MONTH",
                 "annualInterestRate":6.9,"scheduleType":"ANNUITY"}""");
        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody())
                .contains("Invalid value 'MONTH' for 'termUnit'")
                .contains("MONTHS", "YEARS");
    }

    @Test
    void malformedJson_fallsBackToGenericMessage() {
        ResponseEntity<String> r = post("/api/loans", "{\"loanType\":");
        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody()).contains("Malformed or unreadable request body");
    }

    @Test
    void invalidFormatOnNonEnumField_fallsBackToGenericMessage() {
        // "abc" is a well-formed JSON string but an invalid BigDecimal: an InvalidFormatException
        // whose target type is NOT an enum, so the handler takes the generic (non-enum) branch.
        ResponseEntity<String> r = post("/api/loans", """
                {"loanType":"CAR","amount":"abc","term":12,"termUnit":"MONTHS",
                 "annualInterestRate":5,"scheduleType":"ANNUITY"}""");
        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody()).contains("Malformed or unreadable request body");
    }

    @Test
    void beanValidationFailure_mapsTo400_namingTheField() {
        // amount 0 violates @DecimalMin("0.01"); the body deserializes fine, so this is a @Valid
        // failure (MethodArgumentNotValidException), not a Jackson parse error.
        ResponseEntity<String> r = post("/api/loans", """
                {"loanType":"CAR","amount":0,"term":12,"termUnit":"MONTHS",
                 "annualInterestRate":5,"scheduleType":"ANNUITY"}""");
        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody()).contains("Invalid request").contains("amount");
    }

    @Test
    void serviceIllegalArgument_mapsTo400() {
        // e.g. a LoanValidator limit breach surfaces as IllegalArgumentException
        given(service.create(any())).willThrow(new IllegalArgumentException("Amount exceeds the maximum of 100."));

        ResponseEntity<String> r = post("/api/loans", VALID_BODY);

        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody()).contains("Amount exceeds the maximum of 100.");
    }

    @Test
    void unexpectedError_mapsTo500_withoutLeakingInternals() {
        given(service.create(any())).willThrow(new RuntimeException("boom: internal detail"));

        ResponseEntity<String> r = post("/api/loans", VALID_BODY);

        assertThat(r.getStatusCode().value()).isEqualTo(500);
        assertThat(r.getBody())
                .contains("unexpected error occurred")   // generic message from application.yml
                .doesNotContain("boom");                 // server-side detail is not leaked to the client
    }

    @Test
    void optimisticLockConflict_mapsTo409WithConflictMessage() {
        // When a concurrent update wins first, the service's @Version write throws
        // OptimisticLockingFailureException; the handler must turn that into a 409.
        given(service.update(anyLong(), any())).willThrow(new OptimisticLockingFailureException("stale version"));

        ResponseEntity<String> r = put();

        assertThat(r.getStatusCode().value()).isEqualTo(409);
        assertThat(r.getBody()).contains("modified by another request");
    }

    private ResponseEntity<String> post(String path, String json) {
        return send(HttpMethodBody.POST, path, json);
    }

    private ResponseEntity<String> put() {
        return send(HttpMethodBody.PUT, "/api/loans/1", ApiExceptionHandlerTest.VALID_BODY);
    }

    private enum HttpMethodBody { POST, PUT }

    /** Send a body, returning the response without throwing on 4xx (exchange skips error handling). */
    private ResponseEntity<String> send(HttpMethodBody method, String path, String json) {
        RestClient.RequestBodySpec spec = (method == HttpMethodBody.POST
                ? RestClient.create().post()
                : RestClient.create().put())
                .uri("http://localhost:" + port + path)
                .contentType(MediaType.APPLICATION_JSON);
        return spec.body(json)
                .exchange((_, response) -> ResponseEntity.status(response.getStatusCode())
                        .body(new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8)));
    }
}
