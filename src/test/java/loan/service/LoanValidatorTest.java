package loan.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import loan.config.LoanMessages;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.domain.TermUnit;
import loan.web.dto.LoanRequest;
import org.junit.jupiter.api.Test;

class LoanValidatorTest {

    // mirrors the application.yml defaults: 40 years / 100M / 100% APR / 1970..2100
    private final LoanValidator validator = new LoanValidator(
            480, new BigDecimal("100000000.00"), new BigDecimal("100"),
            "1970-01-01", "2100-12-31", messages());

    @Test
    void acceptsRequestWithinAllLimits() {
        assertThatCode(() -> validator.validate(req(30, TermUnit.YEARS, "200000", "4.5", null)))
                .doesNotThrowAnyException();
    }

    @Test
    void acceptsValuesExactlyAtTheLimit() {
        assertThatCode(() -> validator.validate(req(480, TermUnit.MONTHS, "100000000.00", "100", null)))
                .doesNotThrowAnyException();
        assertThatCode(() -> validator.validate(req(40, TermUnit.YEARS, "100000000.00", "100", null)))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsTermOverMax_inBothYearsAndMonths() {
        assertThatThrownBy(() -> validator.validate(req(41, TermUnit.YEARS, "1000", "5", null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Term");
        assertThatThrownBy(() -> validator.validate(req(481, TermUnit.MONTHS, "1000", "5", null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Term");
    }

    @Test
    void rejectsAmountOverMax() {
        assertThatThrownBy(() -> validator.validate(req(12, TermUnit.MONTHS, "100000000.01", "5", null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Amount");
    }

    @Test
    void rejectsInterestRateOverMax() {
        assertThatThrownBy(() -> validator.validate(req(12, TermUnit.MONTHS, "1000", "100.001", null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("interest rate");
    }

    @Test
    void rejectsAbsurdTerm_withoutIntOverflow() {
        // 200,000,000 years * 12 overflows int; validator computes months as long, so this is a
        // clean rejection (a 400), not a wrapped-negative term that would blow up the generator.
        assertThatThrownBy(() -> validator.validate(req(200_000_000, TermUnit.YEARS, "1000", "5", null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Term");
    }

    @Test
    void acceptsNullAndInRangeStartDate() {
        assertThatCode(() -> validator.validate(req(12, TermUnit.MONTHS, "1000", "5", null)))
                .doesNotThrowAnyException();
        assertThatCode(() -> validator.validate(req(12, TermUnit.MONTHS, "1000", "5", LocalDate.of(2026, 1, 1))))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsStartDateOutOfRange() {
        assertThatThrownBy(() -> validator.validate(req(12, TermUnit.MONTHS, "1000", "5", LocalDate.of(1969, 12, 31))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Start date");
        assertThatThrownBy(() -> validator.validate(req(12, TermUnit.MONTHS, "1000", "5", LocalDate.of(2101, 1, 1))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Start date");
    }

    private static LoanRequest req(int term, TermUnit unit, String amount, String rate, LocalDate startDate) {
        return new LoanRequest(LoanType.CONSUMER, new BigDecimal(amount), term, unit,
                new BigDecimal(rate), RepaymentScheduleType.ANNUITY, startDate);
    }

    private static LoanMessages messages() {
        LoanMessages m = new LoanMessages();
        m.setTermExceedsMax("Term exceeds the maximum of %s months (%s years).");
        m.setAmountExceedsMax("Amount exceeds the maximum of %s.");
        m.setRateExceedsMax("Annual interest rate exceeds the maximum of %s%%.");
        m.setStartDateOutOfRange("Start date must be between %s and %s.");
        return m;
    }
}
