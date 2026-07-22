package loan.schedule;

import loan.domain.Loan;
import loan.domain.RepaymentScheduleType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public record RepaymentSchedule(
        Long loanId,
        RepaymentScheduleType type,
        BigDecimal principal,
        BigDecimal totalInterest,
        BigDecimal totalPaid,
        List<ScheduleEntry> entries) {

    /** Builds a schedule from its entries, rounding the reported totals to cents. */
    public static RepaymentSchedule of(Loan loan, List<ScheduleEntry> entries, BigDecimal totalInterest) {
        BigDecimal principal = loan.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal interest  = totalInterest.setScale(2, RoundingMode.HALF_UP);
        return new RepaymentSchedule(
                loan.getId(), loan.getScheduleType(),
                principal, interest,
                principal.add(interest), entries);
    }
}
