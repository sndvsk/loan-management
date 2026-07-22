package loan.schedule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import loan.domain.Loan;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.schedule.impl.AnnuityScheduleGenerator;
import loan.schedule.impl.BulletScheduleGenerator;
import loan.schedule.impl.EqualPrincipalScheduleGenerator;
import org.junit.jupiter.api.Test;

class ScheduleGeneratorFactoryTest {

    @Test
    void dispatchesToTheGeneratorMatchingTheLoansScheduleType() {
        ScheduleGeneratorFactory factory = new ScheduleGeneratorFactory(List.of(
                new AnnuityScheduleGenerator(), new BulletScheduleGenerator(), new EqualPrincipalScheduleGenerator()));

        assertThat(factory.generate(loan(RepaymentScheduleType.BULLET)).type())
                .isEqualTo(RepaymentScheduleType.BULLET);
        assertThat(factory.generate(loan(RepaymentScheduleType.EQUAL_PRINCIPAL)).type())
                .isEqualTo(RepaymentScheduleType.EQUAL_PRINCIPAL);
    }

    @Test
    void throwsWhenNoGeneratorSupportsTheType() {
        // registry only has ANNUITY, so a BULLET loan has no generator
        ScheduleGeneratorFactory factory = new ScheduleGeneratorFactory(List.of(new AnnuityScheduleGenerator()));

        assertThatThrownBy(() -> factory.generate(loan(RepaymentScheduleType.BULLET)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported schedule type");
    }

    private static Loan loan(RepaymentScheduleType type) {
        return Loan.builder().loanType(LoanType.OTHER).amount(new BigDecimal("1000")).termMonths(12)
                .annualInterestRate(new BigDecimal("5")).scheduleType(type)
                .startDate(LocalDate.of(2026, 1, 1)).build();
    }
}
