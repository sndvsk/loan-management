package loan.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** JPA entity; Lombok removes getters/setters/ctors/builder. */
@Entity
@Table(name = "loans")
@Getter
@Setter
@NoArgsConstructor          // required by JPA
@AllArgsConstructor
@Builder
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Optimistic-lock counter; JPA bumps it on each update and rejects a stale write. */
    @Version
    private Long version;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LoanType loanType;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private Integer termMonths;

    @Column(nullable = false, precision = 6, scale = 3)
    private BigDecimal annualInterestRate;  // percent, e.g. 4.5 == 4.5%

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RepaymentScheduleType scheduleType;

    @Column(nullable = false)
    private LocalDate startDate;            // first payment is startDate + 1 month
}
