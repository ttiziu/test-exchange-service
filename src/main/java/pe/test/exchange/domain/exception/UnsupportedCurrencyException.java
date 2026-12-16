package pe.test.exchange.domain.exception;

/** Moneda con formato válido pero no soportada por el proveedor de tipos de cambio. */
public class UnsupportedCurrencyException extends DomainException {

    public UnsupportedCurrencyException(String currency) {
        super("Moneda no soportada: " + currency);
    }
}
