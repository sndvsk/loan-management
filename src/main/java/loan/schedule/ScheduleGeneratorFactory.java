package loan.schedule;

import loan.domain.Loan;
import loan.domain.RepaymentScheduleType;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class ScheduleGeneratorFactory {

    private final Map<RepaymentScheduleType, RepaymentScheduleGenerator> registry;

    // Spring injects every generator bean; index them by the type they support.
    // (Explicit constructor here because there's logic — not a plain field assignment.)
    public ScheduleGeneratorFactory(List<RepaymentScheduleGenerator> generators) {
        this.registry = generators.stream().collect(
                Collectors.toUnmodifiableMap(RepaymentScheduleGenerator::supports, g -> g));
    }

    public RepaymentSchedule generate(Loan loan) {
        RepaymentScheduleGenerator generator = registry.get(loan.getScheduleType());
        if (generator == null) {
            throw new IllegalArgumentException("Unsupported schedule type: " + loan.getScheduleType());
        }
        return generator.generate(loan);
    }
}
