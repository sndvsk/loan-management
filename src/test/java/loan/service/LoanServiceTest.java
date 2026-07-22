package loan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import loan.domain.Loan;
import loan.domain.LoanType;
import loan.domain.RepaymentScheduleType;
import loan.domain.TermUnit;
import loan.repository.LoanRepository;
import loan.schedule.RepaymentSchedule;
import loan.schedule.ScheduleGeneratorFactory;
import loan.web.LoanNotFoundException;
import loan.web.dto.LoanRequest;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

/** Service orchestration in isolation — repository/factory/validator are mocked (no Spring, no DB). */
class LoanServiceTest {

    private final LoanRepository loans = mock(LoanRepository.class);
    private final ScheduleGeneratorFactory schedules = mock(ScheduleGeneratorFactory.class);
    private final LoanValidator validator = mock(LoanValidator.class);
    private final LoanService service = new LoanService(loans, schedules, validator);

    private final LoanRequest request = new LoanRequest(LoanType.MORTGAGE, new BigDecimal("200000"), 30,
            TermUnit.YEARS, new BigDecimal("4.5"), RepaymentScheduleType.ANNUITY, LocalDate.of(2026, 1, 1));

    // a sentinel schedule to assert pass-through (records can't be Mockito-mocked, so build a real one)
    private final RepaymentSchedule sentinel = new RepaymentSchedule(
            1L, RepaymentScheduleType.ANNUITY, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of());

    @Test
    void create_validatesThenSaves() {
        when(loans.save(any(Loan.class))).thenAnswer(inv -> withId(inv.getArgument(0)));

        Loan result = service.create(request);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getTermMonths()).isEqualTo(360);   // years normalized by the mapper
        verify(validator).validate(request);
        verify(loans).save(any(Loan.class));
    }

    @Test
    void findById_returnsWhenPresent_throwsWhenMissing() {
        when(loans.findById(1L)).thenReturn(Optional.of(entity()));
        when(loans.findById(2L)).thenReturn(Optional.empty());

        assertThat(service.findById(1L).getId()).isEqualTo(1L);
        assertThatThrownBy(() -> service.findById(2L)).isInstanceOf(LoanNotFoundException.class);
    }

    @Test
    void findAll_delegatesToRepository() {
        Page<Loan> page = new PageImpl<>(List.of(entity()));
        when(loans.findAll(any(Pageable.class))).thenReturn(page);

        assertThat(service.findAll(Pageable.unpaged())).isSameAs(page);
    }

    @Test
    void update_validatesFindsAppliesAndSaves() {
        Loan existing = entity();
        when(loans.findById(1L)).thenReturn(Optional.of(existing));
        when(loans.saveAndFlush(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));

        Loan updated = service.update(1L, request);

        assertThat(updated.getTermMonths()).isEqualTo(360);
        verify(validator).validate(request);
        verify(loans).saveAndFlush(existing);
    }

    @Test
    void update_throwsWhenMissing_andNeverSaves() {
        when(loans.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(9L, request)).isInstanceOf(LoanNotFoundException.class);
        verify(loans, never()).saveAndFlush(any());
    }

    @Test
    void delete_removesWhenExists() {
        when(loans.existsById(1L)).thenReturn(true);
        service.delete(1L);
        verify(loans).deleteById(1L);
    }

    @Test
    void delete_throwsWhenMissing_andNeverDeletes() {
        when(loans.existsById(9L)).thenReturn(false);
        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(LoanNotFoundException.class);
        verify(loans, never()).deleteById(any());
    }

    @Test
    void schedule_generatesForTheFoundLoan() {
        Loan loan = entity();
        when(loans.findById(1L)).thenReturn(Optional.of(loan));
        when(schedules.generate(loan)).thenReturn(sentinel);

        assertThat(service.schedule(1L)).isSameAs(sentinel);
    }

    @Test
    void simulate_validatesAndGeneratesWithoutSaving() {
        when(schedules.generate(any(Loan.class))).thenReturn(sentinel);

        assertThat(service.simulate(request)).isSameAs(sentinel);
        verify(validator).validate(request);
        verify(loans, never()).save(any());
        verify(loans, never()).saveAndFlush(any());
    }

    private static Loan entity() {
        return withId(Loan.builder().loanType(LoanType.MORTGAGE).amount(new BigDecimal("200000")).termMonths(360)
                .annualInterestRate(new BigDecimal("4.5")).scheduleType(RepaymentScheduleType.ANNUITY)
                .startDate(LocalDate.of(2026, 1, 1)).build());
    }

    private static Loan withId(Loan l) {
        l.setId(1L);
        return l;
    }
}
