package pe.test.exchange.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Resultado de la conversión")
public record ConversionResponse(
        @Schema(example = "100") BigDecimal monto,
        @Schema(description = "Monto convertido, redondeado a 2 decimales", example = "370.00") BigDecimal montoConvertido,
        @Schema(example = "USD") String monedaOrigen,
        @Schema(example = "PEN") String monedaDestino,
        @Schema(description = "Tipo de cambio aplicado", example = "3.70") BigDecimal tipoCambio
) {
}
