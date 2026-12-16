package pe.test.exchange.domain.exception;

/** Datos de entrada inválidos (monto, moneda). */
public class InvalidConversionException extends DomainException {

    public InvalidConversionException(String message) {
        super(message);
    }
}
