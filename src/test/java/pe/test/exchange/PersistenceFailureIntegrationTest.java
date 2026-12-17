package pe.test.exchange;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.domain.repository.ConversionRepository;
import pe.test.exchange.domain.service.ExchangeRateProvider;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La conversión se calcula, pero la base de datos falla al guardarla. */
@SpringBootTest
@AutoConfigureMockMvc
class PersistenceFailureIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExchangeRateProvider exchangeRateProvider;

    @MockitoBean
    private ConversionRepository conversionRepository;

    @Test
    void siNoSePuedeGuardar_devuelve500SinResultadoDeConversion() throws Exception {
        when(exchangeRateProvider.getRate(CurrencyCode.of("USD"), CurrencyCode.of("PEN")))
                .thenReturn(new BigDecimal("3.70"));
        when(conversionRepository.save(any()))
                .thenThrow(new DataAccessResourceFailureException("BD no disponible"));

        mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monto\": 100, \"monedaOrigen\": \"USD\", \"monedaDestino\": \"PEN\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Error de persistencia"))
                .andExpect(jsonPath("$.detail").value("No se pudo registrar la conversión; la operación no se completó"))
                .andExpect(jsonPath("$.montoConvertido").doesNotExist());
    }
}
