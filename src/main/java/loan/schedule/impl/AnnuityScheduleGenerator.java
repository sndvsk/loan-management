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
        int termMonths = loan.getTermMonths();
        BigDecimal principal = loan.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthlyRate = Rates.monthly(loan.getAnnualInterestRate());
        BigDecimal payment = annuityPayment(principal, monthlyRate, termMonths);

        List<ScheduleEntry> entries = new ArrayList<>(termMonths);
        BigDecimal balance = principal;
        BigDecimal totalInterest = BigDecimal.ZERO;

        for (int period = 1; period <= termMonths; period++) {
            // Anchored to the start date's day-of-month, clamped in shorter months: Jan 31 ->
            // Feb 28, then *back* to Mar 31. (A cumulative due.plusMonths(1) would drift to the
            // 28th permanently after the first short month.)
            LocalDate due = loan.getStartDate().plusMonths(period);
            BigDecimal interest = balance.multiply(monthlyRate).setScale(2, RoundingMode.HALF_UP);

            // last period clears the rounding residue; before that, .min(balance) guards penny-scale
            // inputs (e.g. amount=0.02, termMonths=4 — valid per DTO validation) where the rounded
            // payment would overshoot the balance.
            BigDecimal principalPart = (period == termMonths)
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

    // Closed-form annuity payment: A = P·i / (1 − (1 + i)^(−n)), with the i = 0 case falling back to P/n.
    private BigDecimal annuityPayment(BigDecimal principal, BigDecimal monthlyRate, int termMonths) {
        if (monthlyRate.signum() == 0) {                                   // zero-interest loan
            return principal.divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_UP);
        }
        BigDecimal onePlusRate = BigDecimal.ONE.add(monthlyRate);
        // pow(termMonths, MC), not pow(termMonths): exact pow on a 20-digit operand multiplies digit
        // count by the exponent (≈7000 digits at 360) before the divide rounds it away anyway.
        BigDecimal factor = BigDecimal.ONE.subtract(             // 1 - (1 + i)^(-n)
                BigDecimal.ONE.divide(onePlusRate.pow(termMonths, Rates.MC), Rates.MC));
        return principal.multiply(monthlyRate).divide(factor, Rates.MC).setScale(2, RoundingMode.HALF_UP);
    }
}
