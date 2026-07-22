package loan.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import loan.domain.Loan;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.domain.TermUnit;
import loan.web.dto.LoanRequest;
import loan.web.dto.LoanResponse;
import org.junit.jupiter.api.Test;

class LoanMapperTest {

    @Test
    void toEntity_normalizesYearsToMonths_andKeepsGivenStartDate() {
        LoanRequest r = new LoanRequest(LoanType.MORTGAGE, new BigDecimal("200000"), 30, TermUnit.YEARS,
                new BigDecimal("4.5"), RepaymentScheduleType.ANNUITY, LocalDate.of(2026, 9, 1));

        Loan l = LoanMapper.toEntity(r);

        assertThat(l.getTermMonths()).isEqualTo(360);   // 30 * 12
        assertThat(l.getLoanType()).isEqualTo(LoanType.MORTGAGE);
        assertThat(l.getAmount()).isEqualByComparingTo("200000");
        assertThat(l.getScheduleType()).isEqualTo(RepaymentScheduleType.ANNUITY);
        assertThat(l.getStartDate()).isEqualTo(LocalDate.of(2026, 9, 1));
    }

    @Test
    void toEntity_keepsMonths_andDefaultsStartDateToToday() {
        LoanRequest r = new LoanRequest(LoanType.CAR, new BigDecimal("20000"), 48, TermUnit.MONTHS,
                new BigDecimal("6.9"), RepaymentScheduleType.EQUAL_PRINCIPAL, null);

        Loan l = LoanMapper.toEntity(r);

        assertThat(l.getTermMonths()).isEqualTo(48);
        assertThat(l.getStartDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void apply_updatesFields_butLeavesStartDateWhenRequestOmitsIt() {
        Loan existing = Loan.builder().loanType(LoanType.CAR).amount(new BigDecimal("1000")).termMonths(12)
                .annualInterestRate(new BigDecimal("5")).scheduleType(RepaymentScheduleType.ANNUITY)
                .startDate(LocalDate.of(2026, 1, 1)).build();
        LoanRequest r = new LoanRequest(LoanType.MORTGAGE, new BigDecimal("250000"), 25, TermUnit.YEARS,
                new BigDecimal("3.9"), RepaymentScheduleType.EQUAL_PRINCIPAL, null);

        LoanMapper.apply(r, existing);

        assertThat(existing.getLoanType()).isEqualTo(LoanType.MORTGAGE);
        assertThat(existing.getTermMonths()).isEqualTo(300);
        assertThat(existing.getScheduleType()).isEqualTo(RepaymentScheduleType.EQUAL_PRINCIPAL);
        assertThat(existing.getStartDate()).isEqualTo(LocalDate.of(2026, 1, 1));   // untouched
    }

    @Test
    void toResponse_copiesEveryField() {
        Loan l = Loan.builder().id(7L).loanType(LoanType.STUDENT).amount(new BigDecimal("10000")).termMonths(24)
                .annualInterestRate(new BigDecimal("3.5")).scheduleType(RepaymentScheduleType.BULLET)
                .startDate(LocalDate.of(2026, 2, 1)).build();

        LoanResponse resp = LoanMapper.toResponse(l);

        assertThat(resp.id()).isEqualTo(7L);
        assertThat(resp.loanType()).isEqualTo(LoanType.STUDENT);
        assertThat(resp.amount()).isEqualByComparingTo("10000");
        assertThat(resp.termMonths()).isEqualTo(24);
        assertThat(resp.annualInterestRate()).isEqualByComparingTo("3.5");
        assertThat(resp.scheduleType()).isEqualTo(RepaymentScheduleType.BULLET);
        assertThat(resp.startDate()).isEqualTo(LocalDate.of(2026, 2, 1));
    }
}
