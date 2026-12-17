package pe.test.exchange.infrastructure.config;

import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Reintento y circuit breaker para ExchangeRate-API (Resilience4j, API programática).
 * <p>
 * Solo los fallos <b>transitorios</b> (timeout, error de red, HTTP 5xx, HTTP 429) se reintentan y cuentan
 * para abrir el circuito. Los errores de cliente (404 moneda no soportada, 403 key inválida) no: repetirlos
 * no cambia el resultado, y no indican que el proveedor esté caído.
 */
@Configuration
@EnableConfigurationProperties(ResilienceProperties.class)
public class ResilienceConfig {

    public static final String NAME = "exchangeRateApi";

    @Bean
    public Retry exchangeRateRetry(ResilienceProperties properties) {
        return buildRetry(properties.retry());
    }

    @Bean
    public CircuitBreaker exchangeRateCircuitBreaker(ResilienceProperties properties) {
        return buildCircuitBreaker(properties.circuitBreaker());
    }

    public static Retry buildRetry(ResilienceProperties.RetryProps props) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(props.maxAttempts())
                .intervalFunction(IntervalFunction.ofExponentialBackoff(props.waitDuration(), 2))
                .retryOnException(ResilienceConfig::isTransient)
                .build();
        return Retry.of(NAME, config);
    }

    public static CircuitBreaker buildCircuitBreaker(ResilienceProperties.CircuitBreakerProps props) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(props.failureRateThreshold())
                .slidingWindowSize(props.slidingWindowSize())
                .minimumNumberOfCalls(props.minimumNumberOfCalls())
                .waitDurationInOpenState(props.waitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(props.permittedCallsInHalfOpenState())
                .recordException(ResilienceConfig::isTransient)
                .build();
        return CircuitBreaker.of(NAME, config);
    }

    /** Timeout / fallo de red (RetryableException), sobrecarga (429) o error del servidor (5xx). */
    static boolean isTransient(Throwable e) {
        if (e instanceof RetryableException) {
            return true;
        }
        return e instanceof FeignException fe && (fe.status() >= 500 || fe.status() == 429);
    }
}
