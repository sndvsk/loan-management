package loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import loan.domain.RepaymentScheduleType;
import loan.schedule.RepaymentScheduleGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Smoke test: the Spring context wires up and every repayment model has a generator bean. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LoanManagementApplicationTests {

    @Autowired
    private List<RepaymentScheduleGenerator> generators;

    @Test
    void contextLoads_withAGeneratorPerRepaymentModel() {
        assertThat(generators).hasSize(RepaymentScheduleType.values().length);
    }
}
