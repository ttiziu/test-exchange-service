package pe.test.exchange.domain.service;

import pe.test.exchange.domain.model.CurrencyCode;

import java.math.BigDecimal;

/**
 * Puerto de dominio: obtiene el tipo de cambio entre dos monedas.
 * La implementación vive en infraestructura (API externa).
 */
public interface ExchangeRateProvider {

    /**
     * @throws pe.test.exchange.domain.exception.UnsupportedCurrencyException si alguna moneda no es soportada
     * @throws pe.test.exchange.domain.exception.ExchangeRateUnavailableException si el proveedor falla
     */
    BigDecimal getRate(CurrencyCode from, CurrencyCode to);
}
