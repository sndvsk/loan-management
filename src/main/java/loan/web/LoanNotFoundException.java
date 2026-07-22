package loan.web;

import lombok.Getter;

@Getter
public class LoanNotFoundException extends RuntimeException {

    private final Long loanId;

    public LoanNotFoundException(Long id) {
        super("Loan not found: " + id);   // server-side message (logs); client text comes from LoanMessages
        this.loanId = id;
    }
}
