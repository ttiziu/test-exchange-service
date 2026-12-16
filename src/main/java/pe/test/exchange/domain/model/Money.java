package pe.test.exchange.domain.model;

import pe.test.exchange.domain.exception.InvalidConversionException;

import java.math.BigDecimal;

/**
 * Value Object: monto positivo en una moneda concreta.
 */
public record Money(BigDecimal amount, CurrencyCode currency) {

    public Money {
        if (amount == null) {
            throw new InvalidConversionException("El monto es obligatorio");
        }
        if (amount.signum() <= 0) {
            throw new InvalidConversionException("El monto debe ser mayor que cero");
        }
        if (currency == null) {
            throw new InvalidConversionException("La moneda es obligatoria");
        }
    }

    public static Money of(BigDecimal amount, String currency) {
        return new Money(amount, CurrencyCode.of(currency));
    }
}
