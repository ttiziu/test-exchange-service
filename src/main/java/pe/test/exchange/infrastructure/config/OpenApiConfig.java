package pe.test.exchange.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Metadatos de la documentación OpenAPI (Swagger UI en /swagger-ui.html). */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI exchangeOpenApi() {
        return new OpenAPI().info(new Info()
                .title("API de Tipo de Cambio")
                .version("1.0.0")
                .description("Convierte montos entre monedas usando ExchangeRate-API y registra cada conversión. "
                        + "Los errores siguen el formato RFC 7807 (ProblemDetail)."));
    }
}
