package loan.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import loan.config.LoanMessages;
import loan.domain.TermUnit;
import loan.web.dto.LoanRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Enforces configurable, realistic upper bounds on loan inputs ({@code loan.limits.*} in
 * application.yml), injected with {@code @Value}; user-facing text comes from {@link LoanMessages}.
 *
 * <p>Bean Validation on the DTO already covers the fixed, structural constraints (non-null,
 * amount &ge; 0.01, rate &ge; 0, term &ge; 1, scale via {@code @Digits}). These config-driven
 * <em>maxima</em> keep simulations realistic and close the int-overflow / unbounded-schedule /
 * date-overflow edge cases documented in DESIGN.md. A violation throws
 * {@link IllegalArgumentException}, which {@code ApiExceptionHandler} maps to a 400 ProblemDetail.
 */
@Component
public class LoanValidator {

    private final int maxTermMonths;
    private final BigDecimal maxAmount;
    private final BigDecimal maxAnnualInterestRate;
    private final LocalDate minStartDate;
    private final LocalDate maxStartDate;
    private final LoanMessages messages;

    public LoanValidator(
            @Value("${loan.limits.max-term-months}") int maxTermMonths,
            @Value("${loan.limits.max-amount}") BigDecimal maxAmount,
            @Value("${loan.limits.max-annual-interest-rate}") BigDecimal maxAnnualInterestRate,
            @Value("${loan.limits.min-start-date}") String minStartDate,
            @Value("${loan.limits.max-start-date}") String maxStartDate,
            LoanMessages messages) {
        this.maxTermMonths = maxTermMonths;
        this.maxAmount = maxAmount;
        this.maxAnnualInterestRate = maxAnnualInterestRate;
        this.minStartDate = LocalDate.parse(minStartDate);
        this.maxStartDate = LocalDate.parse(maxStartDate);
        this.messages = messages;
    }

    /** @throws IllegalArgumentException (-&gt; HTTP 400) if any configured maximum is exceeded. */
    public void validate(LoanRequest req) {
        // Compute in long so an absurd term can't overflow int before we reject it.
        long months = req.termUnit() == TermUnit.YEARS ? (long) req.term() * 12 : req.term();
        if (months > maxTermMonths) {
            throw new IllegalArgumentException(messages.getTermExceedsMax().formatted(maxTermMonths, maxTermMonths / 12));
        }
        if (req.amount().compareTo(maxAmount) > 0) {
            throw new IllegalArgumentException(messages.getAmountExceedsMax().formatted(maxAmount.toPlainString()));
        }
        if (req.annualInterestRate().compareTo(maxAnnualInterestRate) > 0) {
            throw new IllegalArgumentException(messages.getRateExceedsMax().formatted(maxAnnualInterestRate.toPlainString()));
        }
        // startDate is optional (defaults to today later); bounding it keeps startDate + term inside
        // LocalDate's range, so a far-future date can't blow up a date math with a 500.
        LocalDate start = req.startDate();
        if (start != null && (start.isBefore(minStartDate) || start.isAfter(maxStartDate))) {
            throw new IllegalArgumentException(messages.getStartDateOutOfRange().formatted(minStartDate, maxStartDate));
        }
    }
}
