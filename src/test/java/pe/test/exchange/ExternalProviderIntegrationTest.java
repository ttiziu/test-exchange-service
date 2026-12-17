package pe.test.exchange;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pe.test.exchange.infrastructure.persistence.SpringDataConversionRepository;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Flujo completo (HTTP → dominio → Feign real → H2) contra un ExchangeRate-API simulado con WireMock.
 * Comprueba en cada fallo del proveedor el código HTTP, los reintentos y que no se guarda nada.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExternalProviderIntegrationTest {

    private static final WireMockServer PROVIDER = new WireMockServer(options().dynamicPort());
    private static final String LATEST_USD = "/test-key/latest/USD";
    private static final String OK_BODY = """
            {"result":"success","base_code":"USD","conversion_rates":{"USD":1,"PEN":3.70}}
            """;

    static {
        PROVIDER.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("exchange-rate.api.base-url", PROVIDER::baseUrl);
        registry.add("spring.cloud.openfeign.client.config.exchangeRateApi.read-timeout", () -> 300);
        registry.add("exchange-rate.resilience.retry.wait-duration", () -> "1ms");
        registry.add("exchange-rate.resilience.circuit-breaker.sliding-window-size", () -> 4);
        registry.add("exchange-rate.resilience.circuit-breaker.minimum-number-of-calls", () -> 4);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private SpringDataConversionRepository jpaRepository;
    @Autowired
    private CircuitBreaker circuitBreaker;

    @BeforeEach
    void reset() {
        PROVIDER.resetAll();
        circuitBreaker.reset();
        jpaRepository.deleteAll();
    }

    @AfterAll
    static void stop() {
        PROVIDER.stop();
    }

    @Test
    void proveedorOk_convierteYGuarda() throws Exception {
        PROVIDER.stubFor(get(LATEST_USD).willReturn(okJson()));

        convertUsdToPen()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoCambio").value(3.70))
                .andExpect(jsonPath("$.montoConvertido").value(370.00));

        assertThat(jpaRepository.count()).isEqualTo(1);
    }

    @Test
    void proveedorError500_reintentaYDevuelve503SinGuardar() throws Exception {
        PROVIDER.stubFor(get(LATEST_USD).willReturn(aResponse().withStatus(500)));

        convertUsdToPen().andExpect(status().isServiceUnavailable());

        PROVIDER.verify(3, getRequestedFor(urlEqualTo(LATEST_USD)));
        assertThat(jpaRepository.count()).isZero();
    }

    @Test
    void proveedorLento_timeoutDevuelve503SinGuardar() throws Exception {
        PROVIDER.stubFor(get(LATEST_USD).willReturn(okJson().withFixedDelay(1_000)));

        convertUsdToPen().andExpect(status().isServiceUnavailable());

        PROVIDER.verify(3, getRequestedFor(urlEqualTo(LATEST_USD)));
        assertThat(jpaRepository.count()).isZero();
    }

    @Test
    void falloTransitorio_seRecuperaConReintentoYGuarda() throws Exception {
        PROVIDER.stubFor(get(LATEST_USD).inScenario("falla-una-vez").whenScenarioStateIs("Started")
                .willReturn(aResponse().withStatus(503)).willSetStateTo("recuperado"));
        PROVIDER.stubFor(get(LATEST_USD).inScenario("falla-una-vez").whenScenarioStateIs("recuperado")
                .willReturn(okJson()));

        convertUsdToPen().andExpect(status().isOk());

        PROVIDER.verify(2, getRequestedFor(urlEqualTo(LATEST_USD)));
        assertThat(jpaRepository.count()).isEqualTo(1);
    }

    @Test
    void monedaNoSoportada404_devuelve422SinReintentarNiGuardar() throws Exception {
        PROVIDER.stubFor(get("/test-key/latest/XYZ").willReturn(aResponse().withStatus(404)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"result\":\"error\",\"error-type\":\"unsupported-code\"}")));

        mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monto\": 100, \"monedaOrigen\": \"XYZ\", \"monedaDestino\": \"PEN\"}"))
                .andExpect(status().isUnprocessableEntity());

        PROVIDER.verify(1, getRequestedFor(urlEqualTo("/test-key/latest/XYZ")));
        assertThat(jpaRepository.count()).isZero();
    }

    @Test
    void proveedorCaido_abreElCircuitoYDejaDeLlamarlo() throws Exception {
        PROVIDER.stubFor(get(LATEST_USD).willReturn(aResponse().withStatus(503)));

        // El circuito cuenta peticiones: con ventana y mínimo de 4, la 4ª petición fallida lo abre.
        for (int i = 0; i < 4; i++) {
            convertUsdToPen().andExpect(status().isServiceUnavailable());
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        PROVIDER.verify(12, getRequestedFor(urlEqualTo(LATEST_USD))); // 4 peticiones x 3 intentos
        int callsWhenOpened = PROVIDER.findAll(anyRequestedFor(anyUrl())).size();

        convertUsdToPen()
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Servicio de tipo de cambio temporalmente no disponible, intente más tarde"));

        assertThat(PROVIDER.findAll(anyRequestedFor(anyUrl()))).hasSize(callsWhenOpened);
        assertThat(jpaRepository.count()).isZero();
    }

    private ResultActions convertUsdToPen() throws Exception {
        return mockMvc.perform(post("/api/conversion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"monto\": 100, \"monedaOrigen\": \"USD\", \"monedaDestino\": \"PEN\"}"));
    }

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder okJson() {
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(OK_BODY);
    }
}
