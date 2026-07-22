package loan.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import loan.domain.Loan;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.schedule.impl.BulletScheduleGenerator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class BulletScheduleGeneratorTest {

    private final BulletScheduleGenerator gen = new BulletScheduleGenerator();

    @Test
    void interestOnly_untilMaturity_principalRepaidAtEnd() {
        List<ScheduleEntry> entries = gen.generate(loan("10000", 12, "6.0")).entries();
        assertThat(entries.subList(0, entries.size() - 1))
                .allSatisfy(e -> assertThat(e.principal()).isEqualByComparingTo("0"));
        assertThat(entries.getLast().principal()).isEqualByComparingTo("10000");
        assertThat(entries.getLast().remainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void interest_isConstant_onFullPrincipal() {
        RepaymentSchedule s = gen.generate(loan("10000", 12, "6.0"));   // 6%/12 of 10000 = 50.00
        assertThat(s.entries()).allSatisfy(e -> assertThat(e.interest()).isEqualByComparingTo("50.00"));
        assertThat(s.totalInterest()).isEqualByComparingTo("600.00");
    }

    @Test
    void principalSum_equalsAmount_totalsConsistent() {
        RepaymentSchedule s = gen.generate(loan("10000", 12, "6.0"));
        assertThat(principalSum(s)).isEqualByComparingTo("10000");
        assertThat(s.totalPaid()).isEqualByComparingTo(s.principal().add(s.totalInterest()));
    }

    @Test
    void goldenValues() {   // 10k @ 3.5% / 24mo: interest 29.17 each period, principal only at maturity
        RepaymentSchedule s = gen.generate(loan("10000", 24, "3.5"));
        assertThat(s.entries()).hasSize(24);
        assertThat(s.entries()).allSatisfy(e -> assertThat(e.interest()).isEqualByComparingTo("29.17"));
        assertThat(s.totalInterest()).isEqualByComparingTo("700.08");
        assertThat(s.entries().getLast().principal()).isEqualByComparingTo("10000");
        assertThat(s.entries().getLast().payment()).isEqualByComparingTo("10029.17");
    }

    @Test
    void zeroInterest_onlyFinalPrincipalPayment() {
        RepaymentSchedule s = gen.generate(loan("10000", 12, "0.0"));
        assertThat(s.totalInterest()).isEqualByComparingTo("0");
        List<ScheduleEntry> entries = s.entries();
        assertThat(entries.subList(0, entries.size() - 1))
                .allSatisfy(e -> assertThat(e.payment()).isEqualByComparingTo("0"));
        assertThat(entries.getLast().payment()).isEqualByComparingTo("10000");
    }

    @Test
    void singlePeriod_paysInterestPlusPrincipalOnce() {
        RepaymentSchedule s = gen.generate(loan("5000", 1, "6.0"));
        ScheduleEntry only = s.entries().getFirst();
        assertThat(s.entries()).hasSize(1);
        assertThat(only.interest()).isEqualByComparingTo("25.00");
        assertThat(only.principal()).isEqualByComparingTo("5000");
        assertThat(only.payment()).isEqualByComparingTo("5025.00");
        assertThat(only.remainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void oddAmount_principalRepaidWholeAtMaturity() {
        RepaymentSchedule s = gen.generate(loan("12345.67", 7, "7.3"));
        assertThat(s.entries().getLast().principal()).isEqualByComparingTo("12345.67");
        assertThat(principalSum(s)).isEqualByComparingTo("12345.67");
        assertThat(s.totalInterest()).isEqualByComparingTo("525.70");
    }

    private static BigDecimal principalSum(RepaymentSchedule s) {
        return s.entries().stream().map(ScheduleEntry::principal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Loan loan(String amount, int months, String annualRate) {
        return Loan.builder()
                .loanType(LoanType.STUDENT)      // e.g. a student loan; the generator ignores loanType
                .amount(new BigDecimal(amount))
                .termMonths(months)
                .annualInterestRate(new BigDecimal(annualRate))
                .scheduleType(RepaymentScheduleType.BULLET)
                .startDate(LocalDate.of(2026, 1, 1))
                .build();
    }
}
