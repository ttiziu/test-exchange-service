package pe.test.exchange.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.test.exchange.domain.service.CurrencyConversionService;
import pe.test.exchange.domain.service.ExchangeRateProvider;

import java.time.Clock;

/** Registra los servicios de dominio (POJOs sin dependencias de Spring). */
@Configuration
public class DomainConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public CurrencyConversionService currencyConversionService(ExchangeRateProvider exchangeRateProvider, Clock clock) {
        return new CurrencyConversionService(exchangeRateProvider, clock);
    }
}
