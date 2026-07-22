package loan.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import loan.domain.Loan;
import loan.domain.RepaymentScheduleType;
import loan.schedule.impl.AnnuityScheduleGenerator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class AnnuityScheduleGeneratorTest {

    private final AnnuityScheduleGenerator gen = new AnnuityScheduleGenerator();

    @Test
    void fullyAmortises_principalSumEqualsAmount() {
        RepaymentSchedule s = gen.generate(loan("10000", 12, "6.0"));

        BigDecimal principalSum = s.entries().stream()
                .map(ScheduleEntry::principal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(s.entries()).hasSize(12);
        assertThat(principalSum).isEqualByComparingTo("10000");
        assertThat(s.entries().getLast().remainingBalance()).isEqualByComparingTo("0");
        assertThat(s.totalPaid()).isEqualByComparingTo(s.principal().add(s.totalInterest()));
    }

    @Test
    void nonFinalPayments_areEqual() {
        RepaymentSchedule s = gen.generate(loan("200000", 360, "4.5"));
        List<ScheduleEntry> entries = s.entries();

        BigDecimal expected = entries.getFirst().payment();
        assertThat(entries.subList(0, entries.size() - 1))
                .allSatisfy(e -> assertThat(e.payment()).isEqualByComparingTo(expected));
    }

    @Test
    void everyPeriod_paymentEqualsPrincipalPlusInterest_andBalanceDeclines() {
        RepaymentSchedule s = gen.generate(loan("10000", 12, "6.0"));
        BigDecimal prev = new BigDecimal("10000");
        for (ScheduleEntry e : s.entries()) {
            assertThat(e.payment()).isEqualByComparingTo(e.principal().add(e.interest()));
            assertThat(e.remainingBalance()).isLessThan(prev);
            prev = e.remainingBalance();
        }
    }

    @Test
    void zeroInterest_splitsEvenlyWithNoInterest() {
        RepaymentSchedule s = gen.generate(loan("1200", 12, "0.0"));
        assertThat(s.entries()).allSatisfy(e -> assertThat(e.payment()).isEqualByComparingTo("100"));
        assertThat(s.totalInterest()).isEqualByComparingTo("0");
        assertThat(s.entries().getLast().remainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void dueDates_startOneMonthAfterStartDate() {
        RepaymentSchedule s = gen.generate(loan("1000", 3, "5.0"));
        assertThat(s.entries().getFirst().dueDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(s.entries().getLast().dueDate()).isEqualTo(LocalDate.of(2026, 4, 1));
    }

    @Test
    void dueDates_anchorToStartDay_clampingOnlyInShortMonths() {
        // Month-end start: Feb clamps to the 28th, but later months return to the 31st/30th —
        // anchored to the start date's day, not drifting cumulatively from February.
        Loan l = Loan.builder()
                .amount(new BigDecimal("1200"))
                .termMonths(4)
                .annualInterestRate(new BigDecimal("5.0"))
                .scheduleType(RepaymentScheduleType.ANNUITY)
                .startDate(LocalDate.of(2026, 1, 31))
                .build();
        assertThat(gen.generate(l).entries().stream().map(ScheduleEntry::dueDate))
                .containsExactly(
                        LocalDate.of(2026, 2, 28),
                        LocalDate.of(2026, 3, 31),
                        LocalDate.of(2026, 4, 30),
                        LocalDate.of(2026, 5, 31));
    }

    @Test
    void goldenValues_knownMortgage() {   // 200k @ 4.5% / 30y -> the published monthly P&I is 1013.37
        RepaymentSchedule s = gen.generate(loan("200000", 360, "4.5"));
        ScheduleEntry first = s.entries().getFirst();
        assertThat(s.entries()).hasSize(360);
        assertThat(first.payment()).isEqualByComparingTo("1013.37");
        assertThat(first.interest()).isEqualByComparingTo("750.00");   // 200000 * 0.045/12
        assertThat(first.principal()).isEqualByComparingTo("263.37");
        assertThat(s.totalInterest()).isEqualByComparingTo("164813.83");
        assertThat(s.entries().getLast().remainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void goldenValues_shortLoan() {        // 10k @ 6% / 12mo -> standard annuity payment 860.66
        RepaymentSchedule s = gen.generate(loan("10000", 12, "6.0"));
        assertThat(s.entries().getFirst().payment()).isEqualByComparingTo("860.66");
        assertThat(s.entries().getFirst().interest()).isEqualByComparingTo("50.00");
        assertThat(s.totalInterest()).isEqualByComparingTo("327.96");
    }

    @Test
    void principalRises_interestFalls_overTheTerm() {
        List<ScheduleEntry> es = gen.generate(loan("10000", 12, "6.0")).entries();
        for (int k = 1; k < es.size(); k++) {
            assertThat(es.get(k).principal()).isGreaterThanOrEqualTo(es.get(k - 1).principal());
            assertThat(es.get(k).interest()).isLessThanOrEqualTo(es.get(k - 1).interest());
        }
    }

    @Test
    void singlePeriod_repaysEverythingOnce() {
        RepaymentSchedule s = gen.generate(loan("5000", 1, "6.0"));
        ScheduleEntry only = s.entries().getFirst();
        assertThat(s.entries()).hasSize(1);
        assertThat(only.principal()).isEqualByComparingTo("5000");
        assertThat(only.interest()).isEqualByComparingTo("25.00");     // 5000 * 0.005
        assertThat(only.payment()).isEqualByComparingTo("5025.00");
        assertThat(only.remainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void pennyScale_noNegativePrincipal_sumMatches() {
        RepaymentSchedule s = gen.generate(loan("0.05", 4, "10.0"));
        assertThat(s.entries()).allSatisfy(e -> assertThat(e.principal()).isGreaterThanOrEqualTo(BigDecimal.ZERO));
        assertThat(principalSum(s)).isEqualByComparingTo("0.05");
        assertThat(s.entries().getLast().remainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    void highInterestRate_stillFullyAmortises() {
        RepaymentSchedule s = gen.generate(loan("5000", 24, "99.0"));
        assertThat(s.entries()).allSatisfy(e -> {
            assertThat(e.principal()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
            assertThat(e.interest()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        });
        assertThat(principalSum(s)).isEqualByComparingTo("5000");
        assertThat(s.entries().getLast().remainingBalance()).isEqualByComparingTo("0");
    }

    private static BigDecimal principalSum(RepaymentSchedule s) {
        return s.entries().stream().map(ScheduleEntry::principal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Lombok @Builder makes fixtures compact
    private static Loan loan(String amount, int months, String annualRate) {
        return Loan.builder()
                .amount(new BigDecimal(amount))
                .termMonths(months)
                .annualInterestRate(new BigDecimal(annualRate))
                .scheduleType(RepaymentScheduleType.ANNUITY)
                .startDate(LocalDate.of(2026, 1, 1))
                .build();
    }
}
