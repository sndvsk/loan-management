package loan.web;

import loan.domain.Loan;
import loan.domain.TermUnit;
import loan.web.dto.LoanRequest;
import loan.web.dto.LoanResponse;
import java.time.LocalDate;

/** DTO &lt;-&gt; entity, including term normalization to months. */
public final class LoanMapper {

    public static Loan toEntity(LoanRequest r) {
        return Loan.builder()
                .loanType(r.loanType())
                .amount(r.amount())
                .termMonths(toMonths(r))
                .annualInterestRate(r.annualInterestRate())
                .scheduleType(r.scheduleType())
                .startDate(r.startDate() != null ? r.startDate() : LocalDate.now())
                .build();
    }

    public static void apply(LoanRequest r, Loan l) {  // for updates (mutates existing)
        l.setLoanType(r.loanType());
        l.setAmount(r.amount());
        l.setTermMonths(toMonths(r));
        l.setAnnualInterestRate(r.annualInterestRate());
        l.setScheduleType(r.scheduleType());
        if (r.startDate() != null) l.setStartDate(r.startDate());
    }

    public static LoanResponse toResponse(Loan l) {
        return new LoanResponse(l.getId(), l.getLoanType(), l.getAmount(), l.getTermMonths(),
                                l.getAnnualInterestRate(), l.getScheduleType(), l.getStartDate());
    }

    private static int toMonths(LoanRequest r) {
        return r.termUnit() == TermUnit.YEARS ? r.term() * 12 : r.term();
    }

    private LoanMapper() {}
}
