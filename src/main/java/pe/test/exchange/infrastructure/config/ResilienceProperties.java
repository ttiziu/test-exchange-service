package pe.test.exchange.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Parámetros de reintento y circuit breaker para el proveedor de tipo de cambio ({@code application.yaml}). */
@ConfigurationProperties(prefix = "exchange-rate.resilience")
public record ResilienceProperties(RetryProps retry, CircuitBreakerProps circuitBreaker) {

    /**
     * @param maxAttempts  intentos totales (1 = sin reintento)
     * @param waitDuration espera antes del primer reintento; se duplica en cada intento (backoff exponencial)
     */
    public record RetryProps(int maxAttempts, Duration waitDuration) {
    }

    /**
     * @param failureRateThreshold          % de fallos que abre el circuito
     * @param slidingWindowSize             nº de peticiones recientes que se evalúan (cada petición incluye sus reintentos)
     * @param minimumNumberOfCalls          peticiones mínimas antes de calcular el % de fallos
     * @param waitDurationInOpenState       tiempo que el circuito permanece abierto
     * @param permittedCallsInHalfOpenState llamadas de prueba al pasar a semiabierto
     */
    public record CircuitBreakerProps(float failureRateThreshold,
                                      int slidingWindowSize,
                                      int minimumNumberOfCalls,
                                      Duration waitDurationInOpenState,
                                      int permittedCallsInHalfOpenState) {
    }
}
