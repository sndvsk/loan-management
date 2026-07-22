package loan.web.dto;

import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record LoanResponse(
        Long id, LoanType loanType, BigDecimal amount, Integer termMonths,
        BigDecimal annualInterestRate, RepaymentScheduleType scheduleType, LocalDate startDate) {}
