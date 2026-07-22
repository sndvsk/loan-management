package loan.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import loan.TestcontainersConfiguration;
import loan.domain.Loan;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

/**
 * Proves @Version optimistic locking is active: the version increments on update, and a write based
 * on a stale version is rejected. (@DataJpaTest lives in a Boot-4 test slice that isn't on the
 * classpath, so this uses the full context with a rolled-back @Transactional method.)
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class LoanRepositoryConcurrencyTest {

    @Autowired private LoanRepository loans;
    @PersistenceContext private EntityManager em;

    @Test
    void version_incrementsOnEachUpdate() {
        Loan saved = loans.saveAndFlush(fixture());
        assertThat(saved.getVersion()).isZero();

        saved.setAmount(new BigDecimal("300000.00"));
        Loan updated = loans.saveAndFlush(saved);
        assertThat(updated.getVersion()).isEqualTo(1L);
    }

    @Test
    void staleUpdate_isRejectedWithOptimisticLockingFailure() {
        Loan saved = loans.saveAndFlush(fixture());   // managed, version 0
        Long id = saved.getId();

        // Simulate a concurrent write that commits first: bump the row's version behind our back.
        em.createNativeQuery("UPDATE loans SET version = version + 1 WHERE id = ?1")
                .setParameter(1, id)
                .executeUpdate();

        // Our in-context copy is still at version 0, so its UPDATE targets WHERE version=0 -> 0 rows -> conflict.
        saved.setAmount(new BigDecimal("400000.00"));
        assertThatThrownBy(() -> loans.saveAndFlush(saved))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    private static Loan fixture() {
        return Loan.builder()
                .loanType(LoanType.MORTGAGE)
                .amount(new BigDecimal("200000.00"))
                .termMonths(360)
                .annualInterestRate(new BigDecimal("4.500"))
                .scheduleType(RepaymentScheduleType.ANNUITY)
                .startDate(LocalDate.of(2026, 1, 1))
                .build();
    }
}
