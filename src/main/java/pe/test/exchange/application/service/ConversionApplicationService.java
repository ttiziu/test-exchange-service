package pe.test.exchange.application.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.test.exchange.application.dto.ConversionHistoryResponse;
import pe.test.exchange.application.dto.ConversionRequest;
import pe.test.exchange.application.dto.ConversionResponse;
import pe.test.exchange.application.mapper.ConversionMapper;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.model.Conversion;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.domain.model.Money;
import pe.test.exchange.domain.repository.ConversionRepository;
import pe.test.exchange.domain.service.CurrencyConversionService;

import java.util.List;

/**
 * Caso de uso: orquesta dominio y persistencia; no contiene reglas de negocio.
 * <p>
 * {@code convert} no es transaccional a propósito: la llamada al proveedor externo (lenta y con
 * reintentos) ocurre fuera de cualquier transacción, y solo el guardado abre una transacción corta
 * (la de {@code JpaRepository.save}). Así no se retiene una conexión de BD mientras se espera la red.
 */
@Service
@RequiredArgsConstructor
public class ConversionApplicationService {

    private final CurrencyConversionService conversionService;
    private final ConversionRepository conversionRepository;

    public ConversionResponse convert(ConversionRequest request) {
        if (request == null) {
            throw new InvalidConversionException("El cuerpo de la petición es obligatorio");
        }
        Money source = Money.of(request.monto(), request.monedaOrigen());
        CurrencyCode target = CurrencyCode.of(request.monedaDestino());

        Conversion conversion = conversionService.convert(source, target); // sin transacción: llamada HTTP
        Conversion saved = conversionRepository.save(conversion);          // transacción corta solo para el INSERT
        return ConversionMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ConversionHistoryResponse> history() {
        return conversionRepository.findAll().stream()
                .map(ConversionMapper::toHistoryResponse)
                .toList();
    }
}
