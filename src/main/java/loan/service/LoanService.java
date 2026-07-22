package loan.service;

import loan.domain.Loan;
import loan.repository.LoanRepository;
import loan.schedule.RepaymentSchedule;
import loan.schedule.ScheduleGeneratorFactory;
import loan.web.LoanMapper;
import loan.web.LoanNotFoundException;
import loan.web.dto.LoanRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * @RequiredArgsConstructor injects the final fields; @Slf4j logs major operations. Logging is kept
 * safe: only typed, non-sensitive fields (id, enums, term) are logged — never raw request strings
 * (no log-injection surface) and never amounts/rates at INFO.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)   // reads by default; write methods override to a read-write tx
public class LoanService {

    private final LoanRepository loans;
    private final ScheduleGeneratorFactory schedules;
    private final LoanValidator validator;

    @Transactional
    public Loan create(LoanRequest req) {
        validator.validate(req);
        Loan saved = loans.save(LoanMapper.toEntity(req));
        log.info("Created loan id={} type={} scheduleType={} termMonths={}",
                saved.getId(), saved.getLoanType(), saved.getScheduleType(), saved.getTermMonths());
        return saved;
    }

    public Page<Loan> findAll(Pageable pageable) {
        return loans.findAll(pageable);
    }

    public Loan findById(Long id) {
        return loans.findById(id).orElseThrow(() -> new LoanNotFoundException(id));
    }

    @Transactional
    public Loan update(Long id, LoanRequest req) {
        validator.validate(req);
        Loan l = findById(id);
        LoanMapper.apply(req, l);
        // saveAndFlush so the @Version check runs now: a concurrent stale update throws here (-> 409),
        // and the incremented version is visible for the log below (plain save() defers both to commit).
        Loan saved = loans.saveAndFlush(l);
        log.info("Updated loan id={} version={}", id, saved.getVersion());
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        if (!loans.existsById(id)) {
            throw new LoanNotFoundException(id);
        }
        loans.deleteById(id);
        log.info("Deleted loan id={}", id);
    }

    public RepaymentSchedule schedule(Long id) {
        log.debug("Generating schedule for loan id={}", id);
        return schedules.generate(findById(id));
    }

    public RepaymentSchedule simulate(LoanRequest req) {   // never persisted -> loanId is null
        validator.validate(req);
        log.info("Simulated {} schedule (not persisted)", req.scheduleType());
        return schedules.generate(LoanMapper.toEntity(req));
    }
}
