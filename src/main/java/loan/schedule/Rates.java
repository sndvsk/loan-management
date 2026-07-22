package loan.schedule;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Shared rate helpers; keeps the generators DRY. */
public final class Rates {

    public static final MathContext MC = new MathContext(20, RoundingMode.HALF_UP);

    /** Annual percent (e.g. 4.5) -> monthly decimal rate (e.g. 0.00375). */
    public static BigDecimal monthly(BigDecimal annualPercent) {
        return annualPercent.divide(BigDecimal.valueOf(100), MC)
                            .divide(BigDecimal.valueOf(12), MC);
    }

    private Rates() {}
}
