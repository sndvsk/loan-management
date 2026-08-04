package loan.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void roundsToCurrencyScale_halfUp() {
        assertThat(Money.of("1.005", Currency.EUR).toBigDecimal()).isEqualByComparingTo("1.01");
        assertThat(Money.of("1.004", Currency.EUR).toBigDecimal()).isEqualByComparingTo("1.00");
    }

    @Test
    void scaleFollowsTheCurrency() {
        assertThat(Money.of("100.50", Currency.JPY).toBigDecimal()).isEqualByComparingTo("101"); // 0 minor units
        assertThat(Money.of("100.5", Currency.EUR).toBigDecimal()).isEqualByComparingTo("100.50");
    }

    @Test
    void arithmetic_reRoundsToCents() {
        Money balance = Money.of("200000", Currency.EUR);
        Money interest = balance.times(new BigDecimal("0.00375"));   // 200000 * 0.045/12
        assertThat(interest.toBigDecimal()).isEqualByComparingTo("750.00");
        assertThat(balance.plus(interest).toBigDecimal()).isEqualByComparingTo("200750.00");
        assertThat(balance.minus(interest).toBigDecimal()).isEqualByComparingTo("199250.00");
    }

    @Test
    void dividedBy_splitsAndRounds() {
        assertThat(Money.of("10000", Currency.EUR).dividedBy(3).toBigDecimal()).isEqualByComparingTo("3333.33");
    }

    @Test
    void cappedAt_guardsOvershoot_atLeastZero_guardsNegative() {
        Money balance = Money.of("0.01", Currency.EUR);
        assertThat(Money.of("0.02", Currency.EUR).cappedAt(balance)).isEqualTo(balance);   // never exceed balance
        assertThat(Money.of("-0.03", Currency.EUR).atLeastZero()).isEqualTo(Money.zero(Currency.EUR));
    }

    @Test
    void isZero_isPositive() {
        assertThat(Money.zero(Currency.EUR).isZero()).isTrue();
        assertThat(Money.of("0.01", Currency.EUR).isPositive()).isTrue();
    }

    @Test
    void mixingCurrencies_throws() {
        Money eur = Money.of("10", Currency.EUR);
        Money usd = Money.of("10", Currency.USD);
        assertThatThrownBy(() -> eur.plus(usd))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Currency mismatch");
    }

    @Test
    void equality_ignoresScaleDifferences_withinACurrency() {
        assertThat(Money.of("1.5", Currency.EUR)).isEqualTo(Money.of("1.50", Currency.EUR));
        assertThat(Money.of("1.5", Currency.EUR)).isNotEqualTo(Money.of("1.50", Currency.USD));
    }
}
