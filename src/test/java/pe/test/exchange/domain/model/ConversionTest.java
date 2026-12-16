package pe.test.exchange.domain.model;

import org.junit.jupiter.api.Test;
import pe.test.exchange.domain.exception.InvalidConversionException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversionTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 8, 0);

    @Test
    void calculaMontoConvertido() {
        Conversion c = Conversion.create(Money.of(new BigDecimal("100"), "USD"), CurrencyCode.of("PEN"),
                new BigDecimal("3.70"), NOW);

        assertThat(c.getConvertedAmount()).isEqualByComparingTo("370.00");
        assertThat(c.getExchangeRate()).isEqualByComparingTo("3.70");
        assertThat(c.getCreatedAt()).isEqualTo(NOW);
        assertThat(c.getId()).isNull();
    }

    @Test
    void redondeaADosDecimalesHalfUp() {
        Conversion c = Conversion.create(Money.of(new BigDecimal("10"), "USD"), CurrencyCode.of("PEN"),
                new BigDecimal("3.7255"), NOW);

        assertThat(c.getConvertedAmount()).isEqualTo(new BigDecimal("37.26"));
    }

    @Test
    void rechazaTipoDeCambioCeroONulo() {
        Money source = Money.of(BigDecimal.TEN, "USD");
        CurrencyCode target = CurrencyCode.of("PEN");

        assertThatThrownBy(() -> Conversion.create(source, target, BigDecimal.ZERO, NOW))
                .isInstanceOf(InvalidConversionException.class);
        assertThatThrownBy(() -> Conversion.create(source, target, null, NOW))
                .isInstanceOf(InvalidConversionException.class);
    }
}
