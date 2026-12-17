package pe.test.exchange.application.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.test.exchange.application.dto.ConversionHistoryResponse;
import pe.test.exchange.application.dto.ConversionRequest;
import pe.test.exchange.application.dto.ConversionResponse;
import pe.test.exchange.application.service.ConversionApplicationService;

import java.util.List;

@Tag(name = "Conversión de moneda", description = "Conversión de montos e historial de operaciones")
@RestController
@RequestMapping("/api/conversion")
@RequiredArgsConstructor
public class ConversionController {

    private final ConversionApplicationService conversionApplicationService;

    @Operation(summary = "Convierte un monto",
            description = "Obtiene el tipo de cambio actual, calcula el monto convertido (2 decimales, HALF_UP) y registra la operación.")
    @ApiResponse(responseCode = "200", description = "Conversión realizada y registrada")
    @ApiResponse(responseCode = "400", description = "Monto o moneda inválidos, o JSON mal formado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Moneda con formato válido pero no soportada por el proveedor",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "500", description = "No se pudo registrar la conversión",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Proveedor de tipo de cambio no disponible (error, timeout o circuit breaker abierto)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ConversionResponse convert(@RequestBody ConversionRequest request) {
        return conversionApplicationService.convert(request);
    }

    @Operation(summary = "Historial de conversiones", description = "Conversiones registradas, de la más reciente a la más antigua.")
    @ApiResponse(responseCode = "200", description = "Lista de conversiones")
    @GetMapping
    public List<ConversionHistoryResponse> history() {
        return conversionApplicationService.history();
    }
}
