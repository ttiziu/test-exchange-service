package pe.test.exchange.application.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.test.exchange.application.dto.ConversionResponse;
import pe.test.exchange.application.service.ConversionApplicationService;
import pe.test.exchange.domain.exception.ExchangeRateUnavailableException;
import pe.test.exchange.domain.exception.InvalidConversionException;
import pe.test.exchange.domain.exception.UnsupportedCurrencyException;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConversionController.class)
class ConversionControllerTest {

    private static final String BODY = """
            {"monto": 100, "monedaOrigen": "USD", "monedaDestino": "PEN"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConversionApplicationService service;

    @Test
    void conversionOk() throws Exception {
        when(service.convert(any())).thenReturn(new ConversionResponse(
                new BigDecimal("100"), new BigDecimal("370.00"), "USD", "PEN", new BigDecimal("3.70")));

        mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monto").value(100))
                .andExpect(jsonPath("$.montoConvertido").value(370.00))
                .andExpect(jsonPath("$.monedaOrigen").value("USD"))
                .andExpect(jsonPath("$.monedaDestino").value("PEN"))
                .andExpect(jsonPath("$.tipoCambio").value(3.70));
    }

    @Test
    void entradaInvalidaDevuelve400() throws Exception {
        when(service.convert(any())).thenThrow(new InvalidConversionException("El monto debe ser mayor que cero"));

        mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El monto debe ser mayor que cero"));
    }

    @Test
    void jsonMalformadoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON).content("{monto:"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void monedaNoSoportadaDevuelve422() throws Exception {
        when(service.convert(any())).thenThrow(new UnsupportedCurrencyException("XYZ"));

        mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Moneda no soportada"));
    }

    @Test
    void servicioExternoCaidoDevuelve503() throws Exception {
        when(service.convert(any())).thenThrow(new ExchangeRateUnavailableException("caído", null));

        mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isServiceUnavailable());
    }
}
