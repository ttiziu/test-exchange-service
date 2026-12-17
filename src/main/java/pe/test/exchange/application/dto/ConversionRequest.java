package pe.test.exchange.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Datos de la conversión a realizar")
public record ConversionRequest(
        @Schema(description = "Monto a convertir (mayor que cero)", example = "100", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal monto,
        @Schema(description = "Código ISO 4217 de la moneda de origen", example = "USD", requiredMode = Schema.RequiredMode.REQUIRED)
        String monedaOrigen,
        @Schema(description = "Código ISO 4217 de la moneda de destino", example = "PEN", requiredMode = Schema.RequiredMode.REQUIRED)
        String monedaDestino
) {
}
