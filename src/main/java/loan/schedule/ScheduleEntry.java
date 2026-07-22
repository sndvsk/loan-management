package loan.schedule;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ScheduleEntry(
        int period,
        LocalDate dueDate,
        BigDecimal payment,
        BigDecimal principal,
        BigDecimal interest,
        BigDecimal remainingBalance) {}
