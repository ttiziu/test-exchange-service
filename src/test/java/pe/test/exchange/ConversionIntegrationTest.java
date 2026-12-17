package pe.test.exchange;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import pe.test.exchange.domain.model.CurrencyCode;
import pe.test.exchange.domain.service.ExchangeRateProvider;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Flujo completo (controller → dominio → H2) con el proveedor externo simulado. */
@SpringBootTest
@AutoConfigureMockMvc
class ConversionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExchangeRateProvider exchangeRateProvider;

    @Test
    void convierteYGuardaEnH2() throws Exception {
        AtomicBoolean transactionOpenDuringProviderCall = new AtomicBoolean(true);
        when(exchangeRateProvider.getRate(CurrencyCode.of("USD"), CurrencyCode.of("PEN")))
                .thenAnswer(invocation -> {
                    transactionOpenDuringProviderCall.set(TransactionSynchronizationManager.isActualTransactionActive());
                    return new BigDecimal("3.70");
                });

        mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monto\": 100, \"monedaOrigen\": \"USD\", \"monedaDestino\": \"PEN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.montoConvertido").value(370.00));

        mockMvc.perform(get("/api/conversion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].monedaOrigen").value("USD"))
                .andExpect(jsonPath("$[0].tipoCambio").value(3.70))
                .andExpect(jsonPath("$[0].fecha").exists());

        // La llamada al proveedor externo no debe ocurrir dentro de una transacción de BD.
        assertThat(transactionOpenDuringProviderCall).isFalse();
    }
}
