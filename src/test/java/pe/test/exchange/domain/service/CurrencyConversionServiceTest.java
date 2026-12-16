package pe.test.exchange.domain.service;

import org.junit.jupiter.api.Test;
import pe.test.exchange.domain.model.Conversion;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.domain.model.Money;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CurrencyConversionServiceTest {

    private final ExchangeRateProvider provider = mock(ExchangeRateProvider.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-16T13:00:00Z"), ZoneOffset.UTC);
    private final CurrencyConversionService service = new CurrencyConversionService(provider, clock);

    @Test
    void usaElTipoDeCambioDelProveedor() {
        CurrencyCode usd = CurrencyCode.of("USD");
        CurrencyCode pen = CurrencyCode.of("PEN");
        when(provider.getRate(usd, pen)).thenReturn(new BigDecimal("3.70"));

        Conversion c = service.convert(new Money(new BigDecimal("100"), usd), pen);

        assertThat(c.getConvertedAmount()).isEqualByComparingTo("370");
        assertThat(c.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 12, 16, 13, 0));
        verify(provider).getRate(usd, pen);
    }

    @Test
    void mismaMonedaNoLlamaAlProveedor() {
        Conversion c = service.convert(Money.of(new BigDecimal("50"), "USD"), CurrencyCode.of("usd"));

        assertThat(c.getExchangeRate()).isEqualByComparingTo("1");
        assertThat(c.getConvertedAmount()).isEqualByComparingTo("50");
        verifyNoInteractions(provider);
    }
}
