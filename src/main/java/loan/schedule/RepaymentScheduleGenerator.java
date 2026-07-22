package loan.schedule;

import loan.domain.Loan;
import loan.domain.RepaymentScheduleType;

public interface RepaymentScheduleGenerator {
    RepaymentScheduleType supports();
    RepaymentSchedule generate(Loan loan);
}
