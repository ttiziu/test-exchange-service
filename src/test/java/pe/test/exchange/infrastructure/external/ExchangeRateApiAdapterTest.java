package pe.test.exchange.infrastructure.external;

import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.Test;
import pe.test.exchange.domain.exception.ExchangeRateUnavailableException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.infrastructure.config.ResilienceConfig;
import pe.test.exchange.infrastructure.config.ResilienceProperties;
import pe.test.exchange.infrastructure.external.dto.ExchangeRateApiResponse;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ExchangeRateApiAdapterTest {

    private static final CurrencyCode USD = CurrencyCode.of("USD");
    private static final CurrencyCode PEN = CurrencyCode.of("PEN");

    private final ExchangeRateApiClient client = mock(ExchangeRateApiClient.class);
    // Mismas reglas que producción, con esperas mínimas para que el test sea rápido.
    private final CircuitBreaker circuitBreaker = ResilienceConfig.buildCircuitBreaker(
            new ResilienceProperties.CircuitBreakerProps(50, 4, 4, Duration.ofMinutes(1), 1));
    private final ExchangeRateApiAdapter adapter = new ExchangeRateApiAdapter(client, "test-key",
            ResilienceConfig.buildRetry(new ResilienceProperties.RetryProps(3, Duration.ofMillis(1))),
            circuitBreaker);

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

    @Test
    void error5xxSeReintentaYSiSigueFallandoEsNoDisponible() {
        when(client.getLatestRates("test-key", "USD")).thenThrow(feignError(500));

        assertThatThrownBy(() -> adapter.getRate(USD, PEN))
                .isInstanceOf(ExchangeRateUnavailableException.class);
        verify(client, times(3)).getLatestRates("test-key", "USD");
    }

    @Test
    void fallaTransitoriaSeRecuperaConElReintento() {
        when(client.getLatestRates("test-key", "USD"))
                .thenThrow(timeout())
                .thenReturn(new ExchangeRateApiResponse("success", "USD", Map.of("PEN", new BigDecimal("3.70")), null));

        assertThat(adapter.getRate(USD, PEN)).isEqualByComparingTo("3.70");
        verify(client, times(2)).getLatestRates("test-key", "USD");
    }

    @Test
    void erroresDeClienteNoSeReintentan() {
        when(client.getLatestRates("test-key", "XYZ")).thenThrow(feignError(404));
        when(client.getLatestRates("test-key", "USD")).thenThrow(feignError(403));

        assertThatThrownBy(() -> adapter.getRate(CurrencyCode.of("XYZ"), PEN))
                .isInstanceOf(UnsupportedCurrencyException.class);
        assertThatThrownBy(() -> adapter.getRate(USD, PEN))
                .isInstanceOf(ExchangeRateUnavailableException.class);
        verify(client, times(1)).getLatestRates("test-key", "XYZ");
        verify(client, times(1)).getLatestRates("test-key", "USD");
    }

    @Test
    void elCircuitoCuentaPeticionesNoIntentos() {
        when(client.getLatestRates("test-key", "USD")).thenThrow(feignError(503));

        // Ventana de 4 peticiones, mínimo 4: 3 peticiones fallidas (9 intentos) aún no abren el circuito.
        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> adapter.getRate(USD, PEN)).isInstanceOf(ExchangeRateUnavailableException.class);
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(3);
        verify(client, times(9)).getLatestRates("test-key", "USD");

        // La 4ª petición fallida completa la ventana con 100 % de fallos -> se abre.
        assertThatThrownBy(() -> adapter.getRate(USD, PEN)).isInstanceOf(ExchangeRateUnavailableException.class);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        verify(client, times(12)).getLatestRates("test-key", "USD");
    }

    @Test
    void circuitoAbiertoFallaAlInstanteSinLlamarNiReintentar() {
        circuitBreaker.transitionToOpenState();

        assertThatThrownBy(() -> adapter.getRate(USD, PEN))
                .isInstanceOf(ExchangeRateUnavailableException.class)
                .hasMessageContaining("temporalmente");
        verifyNoMoreInteractions(client);
    }

    @Test
    void peticionRecuperadaConReintentoCuentaComoExito() {
        when(client.getLatestRates("test-key", "USD"))
                .thenThrow(timeout())
                .thenReturn(new ExchangeRateApiResponse("success", "USD", Map.of("PEN", new BigDecimal("3.70")), null));

        adapter.getRate(USD, PEN);

        assertThat(circuitBreaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);
        assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isZero();
    }

    @Test
    void erroresDeClienteNoAbrenElCircuito() {
        when(client.getLatestRates("test-key", "XYZ")).thenThrow(feignError(404));

        for (int i = 0; i < 6; i++) {
            assertThatThrownBy(() -> adapter.getRate(CurrencyCode.of("XYZ"), PEN))
                    .isInstanceOf(UnsupportedCurrencyException.class);
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    private static RetryableException timeout() {
        return new RetryableException(-1, "Read timed out", Request.HttpMethod.GET, (Long) null, request());
    }

    private static Request request() {
        return Request.create(Request.HttpMethod.GET, "http://test", Map.of(), null, StandardCharsets.UTF_8, null);
    }

    private static FeignException feignError(int status) {
        return FeignException.errorStatus("getLatestRates",
                feign.Response.builder().status(status).reason("error").request(request()).headers(Map.of()).build());
    }
}
