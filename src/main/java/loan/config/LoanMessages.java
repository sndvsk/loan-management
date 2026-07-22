package loan.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * User-facing message templates ({@code loan.messages.*} in application.yml), bound with
 * {@code @ConfigurationProperties}. Externalized so wording changes need no recompile; the
 * {@code %s} placeholders are filled with {@link String#formatted(Object...)}.
 *
 * <p>This is deliberately a single seam for all user-facing text: see DESIGN.md — swapping it for a
 * Spring {@code MessageSource} + per-locale {@code messages_xx.properties} is all that full i18n
 * would take.
 */
@Component
@ConfigurationProperties(prefix = "loan.messages")
@Getter
@Setter
public class LoanMessages {
    private String termExceedsMax;
    private String amountExceedsMax;
    private String rateExceedsMax;
    private String startDateOutOfRange;
    private String loanNotFound;
    private String invalidRequest;
    private String internalError;
    private String conflict;
    private String invalidEnum;
    private String malformedBody;
}
