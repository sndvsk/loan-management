package loan.web;

import java.util.Arrays;
import java.util.stream.Collectors;
import loan.config.LoanMessages;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.exc.InvalidFormatException;

/**
 * Clean, consistent JSON errors via RFC 9457 {@link ProblemDetail}. Extends
 * {@link ResponseEntityExceptionHandler} so standard Spring MVC exceptions (type mismatch, unreadable
 * body, …) still produce their proper 4xx — the {@code Exception} catch-all below only fires for
 * genuinely unexpected errors, guaranteeing no request yields a raw, unstructured 500.
 */
@Slf4j
@NullMarked   // matches Spring's JSpecify-annotated base class, so the override params line up
@RestControllerAdvice
@RequiredArgsConstructor
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private final LoanMessages messages;

    @ExceptionHandler(LoanNotFoundException.class)
    public ProblemDetail notFound(LoanNotFoundException ex) {
        log.debug("Loan not found: id={}", ex.getLoanId());
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, messages.getLoanNotFound().formatted(ex.getLoanId()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail badRequest(IllegalArgumentException ex) {
        log.debug("Rejected request: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /** Optimistic-lock conflict: another request modified this loan first. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail conflict(OptimisticLockingFailureException ex) {
        log.debug("Optimistic-lock conflict: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, messages.getConflict());
    }

    /** Anything not handled above or by the framework: log the detail server-side, return generic text. */
    @ExceptionHandler(Exception.class)
    public ProblemDetail unexpected(Exception ex) {
        log.error("Unexpected error handling request", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, messages.getInternalError());
    }

    /** Unreadable body: for a bad enum value, say which field it was and list the allowed values. */
    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detail = messages.getMalformedBody();
        if (ex.getCause() instanceof InvalidFormatException ife
                && ife.getTargetType() != null && ife.getTargetType().isEnum()) {
            String field = ife.getPath().isEmpty() ? "value" : ife.getPath().getLast().getPropertyName();
            String allowed = Arrays.stream(ife.getTargetType().getEnumConstants())
                    .map(String::valueOf).collect(Collectors.joining(", "));
            detail = messages.getInvalidEnum().formatted(ife.getValue(), field, allowed);
        }
        log.debug("Unreadable request body: {}", detail);
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /** Bean-validation failures: name the fields that failed instead of a generic message. */
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String fields = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + " " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.debug("Validation failed: {}", fields);
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                messages.getInvalidRequest().formatted(fields));
        return handleExceptionInternal(ex, body, headers, status, request);
    }
}
