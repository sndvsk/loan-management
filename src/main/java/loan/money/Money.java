package loan.money;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * An immutable monetary amount in a given {@link Currency}, always held at the currency's minor-unit
 * scale and rounded {@code HALF_UP}. This is the value type the schedule generators compute in: it
 * owns the "money is scale-N, HALF_UP" rule in one place, so the generators read as the repayment
 * maths (interest, principal, balance) rather than as {@code BigDecimal.setScale(...)} plumbing.
 *
 * <p>Arithmetic is currency-checked — mixing currencies throws rather than silently producing a
 * wrong number. Amounts are re-rounded after every operation, matching how a ledger records whole
 * cents; callers close any accumulated rounding residue in the final period (see the generators).
 */
@NullMarked
public final class Money implements Comparable<Money> {

    private final BigDecimal amount;   // always normalised to currency.scale()
    private final Currency currency;

    private Money(BigDecimal amount, Currency currency) {
        this.currency = currency;
        this.amount = amount.setScale(currency.scale(), RoundingMode.HALF_UP);
    }

    // --- factories -------------------------------------------------------------------------------

    public static Money of(BigDecimal amount, Currency currency) {
        return new Money(amount, currency);
    }

    public static Money of(String amount, Currency currency) {
        return new Money(new BigDecimal(amount), currency);
    }

    public static Money zero(Currency currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    // --- arithmetic ------------------------------------------------------------------------------

    public Money plus(Money other) {
        return new Money(amount.add(sameCurrency(other)), currency);
    }

    public Money minus(Money other) {
        return new Money(amount.subtract(sameCurrency(other)), currency);
    }

    /** Multiply by a dimensionless factor (e.g. a monthly interest rate); result re-rounded to cents. */
    public Money times(BigDecimal factor) {
        return new Money(amount.multiply(factor), currency);
    }

    /** Split into {@code parts} equal shares, each rounded to the minor unit. */
    public Money dividedBy(int parts) {
        return new Money(amount.divide(BigDecimal.valueOf(parts), currency.scale(), RoundingMode.HALF_UP), currency);
    }

    // --- comparisons & clamps --------------------------------------------------------------------

    public Money min(Money other) {
        return compareTo(other) <= 0 ? this : other;
    }

    public Money max(Money other) {
        return compareTo(other) >= 0 ? this : other;
    }

    /** This amount, but never more than {@code ceiling} — guards penny-scale overshoot of the balance. */
    public Money cappedAt(Money ceiling) {
        return min(ceiling);
    }

    /** This amount, but never below zero — keeps a closed-out balance from showing a negative cent. */
    public Money atLeastZero() {
        return max(zero(currency));
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(sameCurrency(other));
    }

    // --- accessors -------------------------------------------------------------------------------

    /** The amount as a {@link BigDecimal} at the currency's scale — the boundary type for persistence/serialization. */
    public BigDecimal toBigDecimal() {
        return amount;
    }

    public Currency currency() {
        return currency;
    }

    // --- object contract -------------------------------------------------------------------------

    private BigDecimal sameCurrency(Money other) {
        if (currency != other.currency) {
            throw new IllegalArgumentException(
                    "Currency mismatch: %s vs %s".formatted(currency, other.currency));
        }
        return other.amount;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        return o instanceof Money m && currency == m.currency && amount.compareTo(m.amount) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(currency, amount.stripTrailingZeros());
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency;
    }
}
