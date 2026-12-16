package pe.test.exchange.domain.exception;

/** El proveedor externo de tipos de cambio no está disponible o respondió con error. */
public class ExchangeRateUnavailableException extends DomainException {

    public ExchangeRateUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
