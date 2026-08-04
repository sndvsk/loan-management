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

/** Bullet — interest-only each period; the whole principal is repaid at maturity. */
@Component
public class BulletScheduleGenerator implements RepaymentScheduleGenerator {

    @Override public RepaymentScheduleType supports() { return RepaymentScheduleType.BULLET; }

    @Override
    public RepaymentSchedule generate(Loan loan) {
        int termMonths = loan.getTermMonths();
        Currency currency = Currency.EUR;                       // EUR assumed today (Loan has no currency yet)
        BigDecimal monthlyRate = Rates.monthly(loan.getAnnualInterestRate());
        Money principal = Money.of(loan.getAmount(), currency);

        // Bullet: interest = P·i on the full principal every period; the whole principal P is repaid
        // at maturity — so each payment is P·i, and P·i + P in the final period.
        List<ScheduleEntry> entries = new ArrayList<>(termMonths);
        Money totalInterest = Money.zero(currency);

        for (int period = 1; period <= termMonths; period++) {
            // Anchored to the start date's day-of-month (clamped in shorter months) — see
            // AnnuityScheduleGenerator for the rationale.
            LocalDate due = loan.getStartDate().plusMonths(period);
            boolean last = (period == termMonths);
            Money interest = principal.times(monthlyRate);
            Money principalPart = last ? principal : Money.zero(currency);
            Money pay = interest.plus(principalPart);
            Money remaining = last ? Money.zero(currency) : principal;

            totalInterest = totalInterest.plus(interest);
            entries.add(new ScheduleEntry(period, due, pay.toBigDecimal(), principalPart.toBigDecimal(),
                                          interest.toBigDecimal(), remaining.toBigDecimal()));
        }
        return RepaymentSchedule.of(loan, entries, totalInterest.toBigDecimal());
    }
}
