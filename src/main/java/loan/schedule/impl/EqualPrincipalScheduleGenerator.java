package loan.schedule.impl;

import loan.domain.Loan;
import loan.domain.RepaymentScheduleType;
import loan.schedule.Rates;
import loan.schedule.RepaymentSchedule;
import loan.schedule.RepaymentScheduleGenerator;
import loan.schedule.ScheduleEntry;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Equal principal — constant principal, declining interest, so total payment falls each period. */
@Component
public class EqualPrincipalScheduleGenerator implements RepaymentScheduleGenerator {

    @Override public RepaymentScheduleType supports() { return RepaymentScheduleType.EQUAL_PRINCIPAL; }

    @Override
    public RepaymentSchedule generate(Loan loan) {
        int n = loan.getTermMonths();
        BigDecimal principal = loan.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal i = Rates.monthly(loan.getAnnualInterestRate());
        BigDecimal fixedPrincipal = principal.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);

        List<ScheduleEntry> entries = new ArrayList<>(n);
        BigDecimal balance = principal;
        BigDecimal totalInterest = BigDecimal.ZERO;

        for (int period = 1; period <= n; period++) {
            // Anchored to the start date's day-of-month (clamped in shorter months) — see
            // AnnuityScheduleGenerator for the rationale.
            LocalDate due = loan.getStartDate().plusMonths(period);
            BigDecimal interest = balance.multiply(i).setScale(2, RoundingMode.HALF_UP);
            // residue lands on the last period; .min(balance) guards penny-scale inputs where
            // the rounded fixed part would overshoot before period n (e.g. amount=0.02, n=4)
            BigDecimal principalPart = (period == n) ? balance : fixedPrincipal.min(balance);
            BigDecimal pay = principalPart.add(interest);

            balance = balance.subtract(principalPart);
            totalInterest = totalInterest.add(interest);
            entries.add(new ScheduleEntry(period, due, pay, principalPart, interest,
                                          balance.max(BigDecimal.ZERO)));
        }
        return RepaymentSchedule.of(loan, entries, totalInterest);
    }
}
