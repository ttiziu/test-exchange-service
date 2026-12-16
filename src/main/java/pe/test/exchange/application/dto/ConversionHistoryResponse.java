package pe.test.exchange.application.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ConversionHistoryResponse(
        Long id,
        BigDecimal monto,
        BigDecimal montoConvertido,
        String monedaOrigen,
        String monedaDestino,
        BigDecimal tipoCambio,
        LocalDateTime fecha
) {
}
