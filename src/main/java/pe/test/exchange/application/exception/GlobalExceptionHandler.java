package pe.test.exchange.application.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import pe.test.exchange.domain.exception.ExchangeRateUnavailableException;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;

/**
 * Traduce excepciones a respuestas HTTP con formato RFC 7807 (ProblemDetail).
 * Extiende ResponseEntityExceptionHandler para que los errores estándar de Spring MVC
 * (404, 405, 415...) mantengan su código correcto y el mismo formato.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(InvalidConversionException.class)
    public ProblemDetail handleInvalid(InvalidConversionException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Solicitud inválida", ex.getMessage());
    }

    @ExceptionHandler(UnsupportedCurrencyException.class)
    public ProblemDetail handleUnsupported(UnsupportedCurrencyException ex) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Moneda no soportada", ex.getMessage());
    }

    @ExceptionHandler(ExchangeRateUnavailableException.class)
    public ProblemDetail handleUnavailable(ExchangeRateUnavailableException ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Servicio externo no disponible", ex.getMessage());
    }

    @ExceptionHandler(DataAccessException.class)
    public ProblemDetail handlePersistence(DataAccessException ex) {
        log.error("Error de persistencia al registrar la conversión", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Error de persistencia",
                "No se pudo registrar la conversión; la operación no se completó");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Error inesperado", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno", "Ocurrió un error inesperado");
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        return ResponseEntity.badRequest().body(
                problem(HttpStatus.BAD_REQUEST, "Solicitud inválida", "El cuerpo de la petición no es un JSON válido"));
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
