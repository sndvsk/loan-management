package loan.schedule.impl;

import loan.domain.Loan;
import loan.domain.RepaymentScheduleType;
import loan.money.Currency;
import loan.money.Money;
import loan.schedule.Rates;
import loan.schedule.RepaymentSchedule;
import loan.schedule.RepaymentScheduleGenerator;
import loan.schedule.ScheduleEntry;
import java.math.BigDecimal;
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
        Currency currency = Currency.EUR;                       // EUR assumed today (Loan has no currency yet)
        BigDecimal monthlyRate = Rates.monthly(loan.getAnnualInterestRate());
        Money principal = Money.of(loan.getAmount(), currency);
        Money payment = annuityPayment(principal, monthlyRate, termMonths);

        List<ScheduleEntry> entries = new ArrayList<>(termMonths);
        Money balance = principal;
        Money totalInterest = Money.zero(currency);

        for (int period = 1; period <= termMonths; period++) {
            // Anchored to the start date's day-of-month, clamped in shorter months: Jan 31 ->
            // Feb 28, then *back* to Mar 31. (A cumulative due.plusMonths(1) would drift to the
            // 28th permanently after the first short month.)
            LocalDate due = loan.getStartDate().plusMonths(period);
            Money interest = balance.times(monthlyRate);

            // last period clears the rounding residue; before that, cappedAt(balance) guards
            // penny-scale inputs (e.g. amount=0.02, termMonths=4 — valid per DTO validation) where
            // the rounded payment would overshoot the balance.
            Money principalPart = (period == termMonths)
                    ? balance
                    : payment.minus(interest).cappedAt(balance);
            Money pay = principalPart.plus(interest);

            balance = balance.minus(principalPart);
            totalInterest = totalInterest.plus(interest);
            entries.add(new ScheduleEntry(period, due, pay.toBigDecimal(), principalPart.toBigDecimal(),
                                          interest.toBigDecimal(), balance.atLeastZero().toBigDecimal()));
        }
        return RepaymentSchedule.of(loan, entries, totalInterest.toBigDecimal());
    }

    // Closed-form annuity payment: A = P·i / (1 − (1 + i)^(−n)), with the i = 0 case falling back to P/n.
    // Kept in BigDecimal at working precision: the factor is divided at 20 digits and only the final
    // payment is rounded to cents (via Money.of), so no intermediate cent-rounding skews the result.
    private Money annuityPayment(Money principal, BigDecimal monthlyRate, int termMonths) {
        if (monthlyRate.signum() == 0) {                                   // zero-interest loan
            return principal.dividedBy(termMonths);
        }
        BigDecimal p = principal.toBigDecimal();
        BigDecimal onePlusRate = BigDecimal.ONE.add(monthlyRate);
        // pow(termMonths, MC), not pow(termMonths): exact pow on a 20-digit operand multiplies digit
        // count by the exponent (≈7000 digits at 360) before the divide rounds it away anyway.
        BigDecimal factor = BigDecimal.ONE.subtract(             // 1 - (1 + i)^(-n)
                BigDecimal.ONE.divide(onePlusRate.pow(termMonths, Rates.MC), Rates.MC));
        BigDecimal raw = p.multiply(monthlyRate).divide(factor, Rates.MC);
        return Money.of(raw, principal.currency());
    }
}
