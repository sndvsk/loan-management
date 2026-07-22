package loan.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import loan.service.LoanService;
import loan.web.dto.LoanRequest;
import loan.web.dto.LoanResponse;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/loans")
@RequiredArgsConstructor
@Tag(name = "Loans", description = """
        Create loans and generate repayment schedules. Typical flow:
        1) POST /api/loans to create a loan (returns its id);
        2) GET /api/loans/{id} to read it back, or GET /api/loans to list;
        3) GET /api/loans/{id}/schedule to see the repayment plan (?format=json|csv|pdf).
        Use POST /api/loans/simulate to compute a schedule without saving.""")
public class LoanController {

    private final LoanService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a loan",
            description = "Stores a loan and returns it with its generated id. "
                    + "The example body is valid — just press Execute. "
                    + "Allowed enum values for the body are in the request Schema (expand *Schema* under the "
                    + "example, or use the field dropdowns): loanType [CONSUMER, CAR, MORTGAGE, STUDENT, OTHER], "
                    + "termUnit [MONTHS, YEARS], scheduleType [ANNUITY, EQUAL_PRINCIPAL, BULLET]. "
                    + "See the loan's schedule via GET /api/loans/{id}/schedule.")
    public LoanResponse create(@Valid @RequestBody LoanRequest req) {
        return LoanMapper.toResponse(service.create(req));
    }

    @GetMapping
    @Operation(summary = "List loans (paged)")
    public PagedModel<LoanResponse> all(@ParameterObject Pageable pageable) {
        return new PagedModel<>(service.findAll(pageable).map(LoanMapper::toResponse));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Fetch one loan by id")
    public LoanResponse one(@PathVariable Long id) {
        return LoanMapper.toResponse(service.findById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a loan", description = "Replaces the loan's fields; the schedule is recomputed on next read.")
    public LoanResponse update(@PathVariable Long id, @Valid @RequestBody LoanRequest req) {
        return LoanMapper.toResponse(service.update(id, req));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a loan")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/{id}/schedule")
    @Operation(summary = "Repayment schedule for a stored loan",
            description = "format=JSON (default) returns the schedule as JSON; CSV and PDF return a file download.")
    public ResponseEntity<?> schedule(@PathVariable Long id,
                                      @RequestParam(defaultValue = "JSON") ExportFormat format) {
        return ScheduleExporter.render(service.schedule(id), format, "loan-" + id);
    }

    @PostMapping("/simulate")
    @Operation(summary = "Repayment schedule for an unsaved loan",
            description = "Computes a schedule without persisting. Same format options as /schedule. "
                    + "The example body is valid — just press Execute. "
                    + "Allowed enum values for the body are in the request Schema (expand *Schema* under the "
                    + "example, or use the field dropdowns): loanType [CONSUMER, CAR, MORTGAGE, STUDENT, OTHER], "
                    + "termUnit [MONTHS, YEARS], scheduleType [ANNUITY, EQUAL_PRINCIPAL, BULLET].")
    public ResponseEntity<?> simulate(@Valid @RequestBody LoanRequest req,
                                      @RequestParam(defaultValue = "JSON") ExportFormat format) {
        return ScheduleExporter.render(service.simulate(req), format, "loan-simulated");
    }
}
