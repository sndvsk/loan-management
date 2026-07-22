package loan.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import loan.domain.Loan;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.schedule.impl.EqualPrincipalScheduleGenerator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class EqualPrincipalScheduleGeneratorTest {

    private final EqualPrincipalScheduleGenerator gen = new EqualPrincipalScheduleGenerator();

    @Test
    void fullyAmortises_principalSumEqualsAmount() {
        RepaymentSchedule s = gen.generate(loan("12000", 12, "6.0"));
        assertThat(principalSum(s)).isEqualByComparingTo("12000");
        assertThat(s.entries().getLast().remainingBalance()).isEqualByComparingTo("0");
        assertThat(s.totalPaid()).isEqualByComparingTo(s.principal().add(s.totalInterest()));
    }

    @Test
    void nonFinalPrincipal_isConstant() {
        List<ScheduleEntry> entries = gen.generate(loan("12000", 12, "6.0")).entries();
        assertThat(entries.subList(0, entries.size() - 1))   // 12000 / 12 = 1000 per period
                .allSatisfy(e -> assertThat(e.principal()).isEqualByComparingTo("1000"));
    }

    @Test
    void totalPayment_declinesEachPeriod_whenInterestPositive() {
        List<ScheduleEntry> entries = gen.generate(loan("12000", 12, "6.0")).entries();
        for (int k = 1; k < entries.size(); k++) {
            assertThat(entries.get(k).payment()).isLessThan(entries.get(k - 1).payment());
        }
    }

    @Test
    void goldenValues_carLoan() {   // 20k @ 6.9% / 48mo: fixed principal 416.67, first interest 115.00
        RepaymentSchedule s = gen.generate(loan("20000", 48, "6.9"));
        ScheduleEntry first = s.entries().getFirst();
        assertThat(s.entries()).hasSize(48);
        assertThat(first.principal()).isEqualByComparingTo("416.67");   // 20000 / 48
        assertThat(first.interest()).isEqualByComparingTo("115.00");    // 20000 * 0.069/12
        assertThat(first.payment()).isEqualByComparingTo("531.67");
        assertThat(s.totalInterest()).isEqualByComparingTo("2817.47");
    }

    @Test
    void zeroInterest_constantPrincipal_noInterest() {
        RepaymentSchedule s = gen.generate(loan("1200", 12, "0.0"));
        assertThat(s.totalInterest()).isEqualByComparingTo("0");
        assertThat(s.entries()).allSatisfy(e -> assertThat(e.payment()).isEqualByComparingTo("100"));
        assertThat(s.entries().getLast().remainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void singlePeriod_repaysEverythingOnce() {
        RepaymentSchedule s = gen.generate(loan("5000", 1, "6.0"));
        ScheduleEntry only = s.entries().getFirst();
        assertThat(s.entries()).hasSize(1);
        assertThat(only.principal()).isEqualByComparingTo("5000");
        assertThat(only.interest()).isEqualByComparingTo("25.00");
        assertThat(only.remainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void oddAmount_sumMatchesToTheCent() {
        RepaymentSchedule s = gen.generate(loan("12345.67", 7, "5.0"));
        assertThat(principalSum(s)).isEqualByComparingTo("12345.67");
        assertThat(s.entries().getLast().remainingBalance()).isEqualByComparingTo("0");
    }

    private static BigDecimal principalSum(RepaymentSchedule s) {
        return s.entries().stream().map(ScheduleEntry::principal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Loan loan(String amount, int months, String annualRate) {
        return Loan.builder()
                .loanType(LoanType.CAR)          // e.g. a car loan; the generator ignores loanType
                .amount(new BigDecimal(amount))
                .termMonths(months)
                .annualInterestRate(new BigDecimal(annualRate))
                .scheduleType(RepaymentScheduleType.EQUAL_PRINCIPAL)
                .startDate(LocalDate.of(2026, 1, 1))
                .build();
    }
}
