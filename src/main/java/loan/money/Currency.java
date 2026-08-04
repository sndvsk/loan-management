package loan.money;

/**
 * A subset of ISO 4217 currencies with their <em>minor-unit</em> scale — the number of decimal
 * places the currency subdivides into (cents = 2, yen/won = 0, dinars = 3). {@link Money} reads
 * this to round to the correct precision, so the rounding rule is per-currency rather than a
 * hard-coded "2" scattered through the maths.
 *
 * <p>EUR is the application default today (see the schedule generators); the rest make the type
 * honest and are what a per-loan currency field would draw from next.
 */
public enum Currency {

    EUR(2), USD(2), GBP(2), CHF(2), JPY(0),
    SEK(2), NOK(2), DKK(2), PLN(2), CZK(2),
    HUF(2), RON(2), BGN(2), ISK(0), UAH(2),
    CAD(2), AUD(2), NZD(2), CNY(2), HKD(2),
    SGD(2), INR(2), BRL(2), ZAR(2), MXN(2),
    KRW(0), RUB(2), TRY(2), AED(2), SAR(2),
    ILS(2), THB(2), MYR(2), IDR(2), PHP(2);

    /** Number of decimal places (minor units) — e.g. 2 for EUR, 0 for JPY. */
    private final int scale;

    Currency(int scale) {
        this.scale = scale;
    }

    /** Decimal places this currency rounds to. */
    public int scale() {
        return scale;
    }
}
