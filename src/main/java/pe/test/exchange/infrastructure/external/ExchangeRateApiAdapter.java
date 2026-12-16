package pe.test.exchange.infrastructure.external;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import pe.test.exchange.domain.exception.ExchangeRateUnavailableException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.domain.service.ExchangeRateProvider;
import pe.test.exchange.infrastructure.external.dto.ExchangeRateApiResponse;

import java.math.BigDecimal;

/**
 * Adaptador (anti-corruption layer) entre ExchangeRate-API y el dominio:
 * traduce respuestas y errores HTTP a conceptos y excepciones de dominio.
 */
@Slf4j
@Component
public class ExchangeRateApiAdapter implements ExchangeRateProvider {

    private static final String SUCCESS = "success";

    private final ExchangeRateApiClient client;
    private final String apiKey;

    public ExchangeRateApiAdapter(ExchangeRateApiClient client,
                                  @Value("${exchange-rate.api.key}") String apiKey) {
        this.client = client;
        this.apiKey = apiKey;
    }

    @Override
    public BigDecimal getRate(CurrencyCode from, CurrencyCode to) {
        ExchangeRateApiResponse response = fetch(from);

        if (response == null || !SUCCESS.equals(response.result()) || response.conversionRates() == null) {
            String errorType = response == null ? "respuesta vacía" : response.errorType();
            throw new ExchangeRateUnavailableException("El proveedor de tipo de cambio respondió con error: " + errorType, null);
        }

        BigDecimal rate = response.conversionRates().get(to.value());
        if (rate == null) {
            throw new UnsupportedCurrencyException(to.value());
        }
        return rate;
    }

    private ExchangeRateApiResponse fetch(CurrencyCode base) {
        try {
            return client.getLatestRates(apiKey, base.value());
        } catch (FeignException.NotFound e) {
            // La API responde 404 "unsupported-code" cuando la moneda base no existe.
            throw new UnsupportedCurrencyException(base.value());
        } catch (FeignException e) {
            // No se loguea la URL completa: contiene la API key.
            log.error("Error llamando a ExchangeRate-API: status={}", e.status());
            throw new ExchangeRateUnavailableException("Servicio de tipo de cambio no disponible", e);
        }
    }
}
