package pe.test.exchange.domain.model;

import pe.test.exchange.domain.exception.InvalidConversionException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entidad de dominio (aggregate root): una conversión de moneda realizada.
 * El monto convertido lo calcula siempre la propia entidad, nunca se recibe de fuera.
 */
public final class Conversion {

    static final int MONEY_SCALE = 2;

    private final Long id;
    private final Money source;
    private final CurrencyCode targetCurrency;
    private final BigDecimal exchangeRate;
    private final BigDecimal convertedAmount;
    private final LocalDateTime createdAt;

    private Conversion(Long id, Money source, CurrencyCode targetCurrency, BigDecimal exchangeRate,
                       BigDecimal convertedAmount, LocalDateTime createdAt) {
        this.id = id;
        this.source = Objects.requireNonNull(source);
        this.targetCurrency = Objects.requireNonNull(targetCurrency);
        this.exchangeRate = Objects.requireNonNull(exchangeRate);
        this.convertedAmount = Objects.requireNonNull(convertedAmount);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    /** Crea una conversión nueva aplicando el tipo de cambio. */
    public static Conversion create(Money source, CurrencyCode targetCurrency, BigDecimal exchangeRate,
                                    LocalDateTime createdAt) {
        if (exchangeRate == null || exchangeRate.signum() <= 0) {
            throw new InvalidConversionException("El tipo de cambio debe ser mayor que cero");
        }
        BigDecimal converted = source.amount().multiply(exchangeRate).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        return new Conversion(null, source, targetCurrency, exchangeRate, converted, createdAt);
    }

    /** Reconstruye una conversión ya persistida (sin recalcular). */
    public static Conversion restore(Long id, Money source, CurrencyCode targetCurrency, BigDecimal exchangeRate,
                                     BigDecimal convertedAmount, LocalDateTime createdAt) {
        return new Conversion(id, source, targetCurrency, exchangeRate, convertedAmount, createdAt);
    }

    public Long getId() { return id; }
    public Money getSource() { return source; }
    public CurrencyCode getTargetCurrency() { return targetCurrency; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public BigDecimal getConvertedAmount() { return convertedAmount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
