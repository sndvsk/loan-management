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

/** Equal principal — constant principal, declining interest, so total payment falls each period. */
@Component
public class EqualPrincipalScheduleGenerator implements RepaymentScheduleGenerator {

    @Override public RepaymentScheduleType supports() { return RepaymentScheduleType.EQUAL_PRINCIPAL; }

    @Override
    public RepaymentSchedule generate(Loan loan) {
        int termMonths = loan.getTermMonths();
        Currency currency = Currency.EUR;                       // EUR assumed today (Loan has no currency yet)
        BigDecimal monthlyRate = Rates.monthly(loan.getAnnualInterestRate());
        Money principal = Money.of(loan.getAmount(), currency);
        // Equal-principal: fixed principal P/n each period; interest = outstanding balance·i;
        // payment = P/n + balance·i, so the total payment declines as the balance falls.
        Money fixedPrincipal = principal.dividedBy(termMonths);

        List<ScheduleEntry> entries = new ArrayList<>(termMonths);
        Money balance = principal;
        Money totalInterest = Money.zero(currency);

        for (int period = 1; period <= termMonths; period++) {
            // Anchored to the start date's day-of-month (clamped in shorter months) — see
            // AnnuityScheduleGenerator for the rationale.
            LocalDate due = loan.getStartDate().plusMonths(period);
            Money interest = balance.times(monthlyRate);
            // residue lands on the last period; cappedAt(balance) guards penny-scale inputs where the
            // rounded fixed part would overshoot before the last period (e.g. amount=0.02, termMonths=4)
            Money principalPart = (period == termMonths) ? balance : fixedPrincipal.cappedAt(balance);
            Money pay = principalPart.plus(interest);

            balance = balance.minus(principalPart);
            totalInterest = totalInterest.plus(interest);
            entries.add(new ScheduleEntry(period, due, pay.toBigDecimal(), principalPart.toBigDecimal(),
                                          interest.toBigDecimal(), balance.atLeastZero().toBigDecimal()));
        }
        return RepaymentSchedule.of(loan, entries, totalInterest.toBigDecimal());
    }
}
