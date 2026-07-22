package loan.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.domain.TermUnit;

/**
 * Request body for creating / updating a loan. The {@code @Schema} examples make Swagger UI
 * pre-fill a valid "Try it out" body, and enum fields render as dropdowns.
 */
public record LoanRequest(

        @Schema(description = "Kind of loan product.", example = "MORTGAGE")
        @NotNull LoanType loanType,

        @Schema(description = "Principal borrowed (euros).", example = "250000.00")
        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,

        @Schema(description = "Loan period length; read together with termUnit.", example = "30")
        @NotNull @Min(1) Integer term,

        @Schema(description = "Whether 'term' is in MONTHS or YEARS.", example = "YEARS")
        @NotNull TermUnit termUnit,

        @Schema(description = "Annual nominal interest rate, percent (upper bound is configurable).", example = "4.5")
        @NotNull @DecimalMin("0.0") @Digits(integer = 3, fraction = 3) BigDecimal annualInterestRate,

        @Schema(description = "How repayments are structured.", example = "ANNUITY")
        @NotNull RepaymentScheduleType scheduleType,

        @Schema(description = "Optional anchor for the first payment; defaults to today. "
                + "Payment dates fall on this day-of-month each period.", example = "2026-09-01")
        LocalDate startDate) {}
