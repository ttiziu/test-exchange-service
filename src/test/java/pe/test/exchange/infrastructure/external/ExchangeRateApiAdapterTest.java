package pe.test.exchange.infrastructure.external;

import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;
import pe.test.exchange.domain.exception.ExchangeRateUnavailableException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.infrastructure.external.dto.ExchangeRateApiResponse;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExchangeRateApiAdapterTest {

    private static final CurrencyCode USD = CurrencyCode.of("USD");
    private static final CurrencyCode PEN = CurrencyCode.of("PEN");

    private final ExchangeRateApiClient client = mock(ExchangeRateApiClient.class);
    private final ExchangeRateApiAdapter adapter = new ExchangeRateApiAdapter(client, "test-key");

    @Test
    void devuelveElTipoDeCambioDeLaMonedaDestino() {
        when(client.getLatestRates("test-key", "USD")).thenReturn(
                new ExchangeRateApiResponse("success", "USD", Map.of("PEN", new BigDecimal("3.70")), null));

        assertThat(adapter.getRate(USD, PEN)).isEqualByComparingTo("3.70");
    }

    @Test
    void monedaDestinoNoPresenteEsNoSoportada() {
        when(client.getLatestRates("test-key", "USD")).thenReturn(
                new ExchangeRateApiResponse("success", "USD", Map.of("EUR", BigDecimal.ONE), null));

        assertThatThrownBy(() -> adapter.getRate(USD, CurrencyCode.of("XYZ")))
                .isInstanceOf(UnsupportedCurrencyException.class)
                .hasMessageContaining("XYZ");
    }

    @Test
    void http404EsMonedaOrigenNoSoportada() {
        when(client.getLatestRates("test-key", "XYZ")).thenThrow(feignError(404));

        assertThatThrownBy(() -> adapter.getRate(CurrencyCode.of("XYZ"), PEN))
                .isInstanceOf(UnsupportedCurrencyException.class);
    }

    @Test
    void otrosErroresHttpSonServicioNoDisponible() {
        when(client.getLatestRates("test-key", "USD")).thenThrow(feignError(403));

        assertThatThrownBy(() -> adapter.getRate(USD, PEN))
                .isInstanceOf(ExchangeRateUnavailableException.class);
    }

    @Test
    void resultadoDeErrorEsServicioNoDisponible() {
        when(client.getLatestRates("test-key", "USD")).thenReturn(
                new ExchangeRateApiResponse("error", null, null, "quota-reached"));

        assertThatThrownBy(() -> adapter.getRate(USD, PEN))
                .isInstanceOf(ExchangeRateUnavailableException.class)
                .hasMessageContaining("quota-reached");
    }

    private static FeignException feignError(int status) {
        Request request = Request.create(Request.HttpMethod.GET, "http://test", Map.of(), null,
                StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("getLatestRates",
                feign.Response.builder().status(status).reason("error").request(request).headers(Map.of()).build());
    }
}
