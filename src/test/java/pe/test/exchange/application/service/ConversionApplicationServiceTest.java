package pe.test.exchange.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.test.exchange.application.dto.ConversionRequest;
import pe.test.exchange.application.dto.ConversionResponse;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;
import pe.test.exchange.domain.model.Conversion;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.domain.model.Money;
import pe.test.exchange.domain.repository.ConversionRepository;
import pe.test.exchange.domain.service.CurrencyConversionService;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversionApplicationServiceTest {

    @Mock
    private CurrencyConversionService conversionService;
    @Mock
    private ConversionRepository conversionRepository;
    @InjectMocks
    private ConversionApplicationService service;

    @Test
    void convierteGuardaYDevuelveRespuesta() {
        Money source = Money.of(new BigDecimal("100"), "USD");
        CurrencyCode target = CurrencyCode.of("PEN");
        Conversion conversion = Conversion.create(source, target, new BigDecimal("3.70"), LocalDateTime.now());
        when(conversionService.convert(source, target)).thenReturn(conversion);
        when(conversionRepository.save(conversion)).thenReturn(conversion);

        ConversionResponse response = service.convert(new ConversionRequest(new BigDecimal("100"), "usd", "pen"));

        assertThat(response.monto()).isEqualByComparingTo("100");
        assertThat(response.montoConvertido()).isEqualByComparingTo("370");
        assertThat(response.monedaOrigen()).isEqualTo("USD");
        assertThat(response.monedaDestino()).isEqualTo("PEN");
        assertThat(response.tipoCambio()).isEqualByComparingTo("3.70");
        verify(conversionRepository).save(conversion);
    }

    @Test
    void entradaInvalidaNoLlamaNiAlProveedorNiALaBD() {
        assertThatThrownBy(() -> service.convert(new ConversionRequest(new BigDecimal("-1"), "USD", "PEN")))
                .isInstanceOf(InvalidConversionException.class);
        assertThatThrownBy(() -> service.convert(null))
                .isInstanceOf(InvalidConversionException.class);
        verifyNoInteractions(conversionService, conversionRepository);
    }

    @Test
    void siElProveedorFallaNoSeGuardaNada() {
        when(conversionService.convert(any(), any())).thenThrow(new UnsupportedCurrencyException("XYZ"));

        assertThatThrownBy(() -> service.convert(new ConversionRequest(BigDecimal.TEN, "USD", "XYZ")))
                .isInstanceOf(UnsupportedCurrencyException.class);
        verify(conversionRepository, never()).save(any());
    }
}
