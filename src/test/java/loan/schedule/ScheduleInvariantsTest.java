package loan.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import loan.domain.Loan;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.schedule.impl.AnnuityScheduleGenerator;
import loan.schedule.impl.BulletScheduleGenerator;
import loan.schedule.impl.EqualPrincipalScheduleGenerator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Property-style sweep: whatever the (amount, rate, term, type), the universal invariants must hold.
 * Covers edge inputs — penny amounts, zero and max interest, single-period, 100M principal, odd
 * amounts — that hand-picked example tests tend to miss.
 */
class ScheduleInvariantsTest {

    private final Map<RepaymentScheduleType, RepaymentScheduleGenerator> generators = Map.of(
            RepaymentScheduleType.ANNUITY, new AnnuityScheduleGenerator(),
            RepaymentScheduleType.EQUAL_PRINCIPAL, new EqualPrincipalScheduleGenerator(),
            RepaymentScheduleType.BULLET, new BulletScheduleGenerator());

    @ParameterizedTest(name = "{3} amount={0} rate={1}% n={2}")
    @CsvSource({
            "0.02, 10,  4, ANNUITY",
            "0.02, 10,  4, EQUAL_PRINCIPAL",
            "0.02, 10,  4, BULLET",
            "0.05, 100, 3, ANNUITY",
            "1200, 0,  12, ANNUITY",
            "1200, 0,  12, EQUAL_PRINCIPAL",
            "1200, 0,  12, BULLET",
            "0.03, 0,   5, EQUAL_PRINCIPAL",
            "10000, 6, 12, ANNUITY",
            "20000, 6.9, 48, EQUAL_PRINCIPAL",
            "10000, 3.5, 24, BULLET",
            "200000, 4.5, 360, ANNUITY",
            "12345.67, 7.3, 7, ANNUITY",
            "12345.67, 7.3, 7, EQUAL_PRINCIPAL",
            "12345.67, 7.3, 7, BULLET",
            "5000, 99, 24, ANNUITY",
            "5000, 99, 24, EQUAL_PRINCIPAL",
            "5000, 100, 36, BULLET",
            "7500, 5, 1, ANNUITY",
            "7500, 5, 1, EQUAL_PRINCIPAL",
            "7500, 5, 1, BULLET",
            "100000000, 8, 480, ANNUITY",
            "100000000, 8, 480, EQUAL_PRINCIPAL",
            "100000000, 8, 480, BULLET",
    })
    void invariantsHoldForEveryInput(String amount, String rate, int months, RepaymentScheduleType type) {
        BigDecimal expected = new BigDecimal(amount).setScale(2, RoundingMode.HALF_UP);
        RepaymentSchedule s = generators.get(type).generate(loan(amount, months, rate, type));
        List<ScheduleEntry> es = s.entries();

        assertThat(es).hasSize(months);

        BigDecimal sumPrincipal = BigDecimal.ZERO;
        BigDecimal sumInterest = BigDecimal.ZERO;
        BigDecimal sumPayment = BigDecimal.ZERO;
        BigDecimal previousBalance = expected;
        int period = 1;
        for (ScheduleEntry e : es) {
            assertThat(e.period()).isEqualTo(period++);
            assertThat(e.principal()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
            assertThat(e.interest()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
            assertThat(e.payment()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
            assertThat(e.payment()).isEqualByComparingTo(e.principal().add(e.interest()));
            assertThat(e.remainingBalance()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
            assertThat(e.remainingBalance()).isLessThanOrEqualTo(previousBalance);   // never grows
            previousBalance = e.remainingBalance();
            sumPrincipal = sumPrincipal.add(e.principal());
            sumInterest = sumInterest.add(e.interest());
            sumPayment = sumPayment.add(e.payment());
        }

        assertThat(sumPrincipal).isEqualByComparingTo(expected);                      // principal fully repaid
        assertThat(es.getLast().remainingBalance()).isEqualByComparingTo("0");        // closes at zero
        assertThat(s.totalInterest()).isEqualByComparingTo(sumInterest);
        assertThat(s.totalPaid()).isEqualByComparingTo(expected.add(sumInterest));    // totalPaid == principal + interest
        assertThat(s.totalPaid()).isEqualByComparingTo(sumPayment);                   // == sum of payments
    }

    private static Loan loan(String amount, int months, String annualRate, RepaymentScheduleType type) {
        return Loan.builder()
                .loanType(LoanType.OTHER)
                .amount(new BigDecimal(amount))
                .termMonths(months)
                .annualInterestRate(new BigDecimal(annualRate))
                .scheduleType(type)
                .startDate(LocalDate.of(2026, 1, 1))
                .build();
    }
}
