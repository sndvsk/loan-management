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

/** Annuity — equal total payment each period; interest on the outstanding balance. */
@Component
public class AnnuityScheduleGenerator implements RepaymentScheduleGenerator {

    @Override public RepaymentScheduleType supports() { return RepaymentScheduleType.ANNUITY; }

    @Override
    public RepaymentSchedule generate(Loan loan) {
        int n = loan.getTermMonths();
        BigDecimal principal = loan.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal i = Rates.monthly(loan.getAnnualInterestRate());
        BigDecimal payment = annuityPayment(principal, i, n);

        List<ScheduleEntry> entries = new ArrayList<>(n);
        BigDecimal balance = principal;
        BigDecimal totalInterest = BigDecimal.ZERO;

        for (int period = 1; period <= n; period++) {
            // Anchored to the start date's day-of-month, clamped in shorter months: Jan 31 ->
            // Feb 28, then *back* to Mar 31. (A cumulative due.plusMonths(1) would drift to the
            // 28th permanently after the first short month.)
            LocalDate due = loan.getStartDate().plusMonths(period);
            BigDecimal interest = balance.multiply(i).setScale(2, RoundingMode.HALF_UP);

            // last period clears the rounding residue; before that, .min(balance) guards penny-scale
            // inputs (e.g. amount=0.02, n=4 — valid per DTO validation) where the rounded payment
            // would overshoot the balance.
            BigDecimal principalPart = (period == n)
                    ? balance
                    : payment.subtract(interest).min(balance);
            BigDecimal pay = principalPart.add(interest);

            balance = balance.subtract(principalPart);
            totalInterest = totalInterest.add(interest);
            entries.add(new ScheduleEntry(period, due, pay, principalPart, interest,
                                          balance.max(BigDecimal.ZERO)));
        }
        return RepaymentSchedule.of(loan, entries, totalInterest);
    }

    private BigDecimal annuityPayment(BigDecimal p, BigDecimal i, int n) {
        if (i.signum() == 0) {                                   // zero-interest loan
            return p.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
        }
        BigDecimal onePlusI = BigDecimal.ONE.add(i);
        // pow(n, MC), not pow(n): exact pow on a 20-digit operand multiplies digit count by n
        // (≈7000 digits at n=360) before the divide rounds it away anyway.
        BigDecimal factor = BigDecimal.ONE.subtract(             // 1 - (1 + i)^(-n)
                BigDecimal.ONE.divide(onePlusI.pow(n, Rates.MC), Rates.MC));
        return p.multiply(i).divide(factor, Rates.MC).setScale(2, RoundingMode.HALF_UP);
    }
}
