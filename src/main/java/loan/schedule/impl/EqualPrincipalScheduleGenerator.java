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
        int termMonths = loan.getTermMonths();
        BigDecimal principal = loan.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthlyRate = Rates.monthly(loan.getAnnualInterestRate());
        // Equal-principal: fixed principal P/n each period; interest = outstanding balance·i;
        // payment = P/n + balance·i, so the total payment declines as the balance falls.
        BigDecimal fixedPrincipal = principal.divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_UP);

        List<ScheduleEntry> entries = new ArrayList<>(termMonths);
        BigDecimal balance = principal;
        BigDecimal totalInterest = BigDecimal.ZERO;

        for (int period = 1; period <= termMonths; period++) {
            // Anchored to the start date's day-of-month (clamped in shorter months) — see
            // AnnuityScheduleGenerator for the rationale.
            LocalDate due = loan.getStartDate().plusMonths(period);
            BigDecimal interest = balance.multiply(monthlyRate).setScale(2, RoundingMode.HALF_UP);
            // residue lands on the last period; .min(balance) guards penny-scale inputs where the
            // rounded fixed part would overshoot before the last period (e.g. amount=0.02, termMonths=4)
            BigDecimal principalPart = (period == termMonths) ? balance : fixedPrincipal.min(balance);
            BigDecimal pay = principalPart.add(interest);

            balance = balance.subtract(principalPart);
            totalInterest = totalInterest.add(interest);
            entries.add(new ScheduleEntry(period, due, pay, principalPart, interest,
                                          balance.max(BigDecimal.ZERO)));
        }
        return RepaymentSchedule.of(loan, entries, totalInterest);
    }
}
