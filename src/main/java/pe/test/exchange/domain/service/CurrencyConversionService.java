package pe.test.exchange.domain.service;

import pe.test.exchange.domain.model.Conversion;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.domain.model.Money;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Servicio de dominio: decide el tipo de cambio a aplicar y crea la conversión.
 */
public class CurrencyConversionService {

    private final ExchangeRateProvider exchangeRateProvider;
    private final Clock clock;

    public CurrencyConversionService(ExchangeRateProvider exchangeRateProvider, Clock clock) {
        this.exchangeRateProvider = exchangeRateProvider;
        this.clock = clock;
    }

    public Conversion convert(Money source, CurrencyCode target) {
        // Misma moneda: tipo de cambio 1, sin llamar al proveedor externo.
        BigDecimal rate = source.currency().equals(target)
                ? BigDecimal.ONE
                : exchangeRateProvider.getRate(source.currency(), target);
        return Conversion.create(source, target, rate, LocalDateTime.now(clock));
    }
}
