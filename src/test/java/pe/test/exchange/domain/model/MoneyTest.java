package pe.test.exchange.domain.model;

import org.junit.jupiter.api.Test;
import pe.test.exchange.domain.exception.InvalidConversionException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void creaMontoValido() {
        Money money = Money.of(new BigDecimal("100"), "usd");
        assertThat(money.amount()).isEqualByComparingTo("100");
        assertThat(money.currency().value()).isEqualTo("USD");
    }

    @Test
    void rechazaMontoNulo() {
        assertThatThrownBy(() -> Money.of(null, "USD"))
                .isInstanceOf(InvalidConversionException.class)
                .hasMessageContaining("obligatorio");
    }

    @Test
    void rechazaMontoCero() {
        assertThatThrownBy(() -> Money.of(BigDecimal.ZERO, "USD"))
                .isInstanceOf(InvalidConversionException.class)
                .hasMessageContaining("mayor que cero");
    }

    @Test
    void rechazaMontoNegativo() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("-5"), "USD"))
                .isInstanceOf(InvalidConversionException.class);
    }
}
