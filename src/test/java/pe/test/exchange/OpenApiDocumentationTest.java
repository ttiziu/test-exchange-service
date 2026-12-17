package pe.test.exchange;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La especificación OpenAPI se genera y documenta los endpoints y sus códigos de error. */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocumentationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void documentaLosEndpointsDeConversion() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("API de Tipo de Cambio"))
                .andExpect(jsonPath("$.paths['/api/conversion'].post").exists())
                .andExpect(jsonPath("$.paths['/api/conversion'].get").exists())
                .andExpect(jsonPath("$.paths['/api/conversion'].post.responses['422']").exists())
                .andExpect(jsonPath("$.paths['/api/conversion'].post.responses['503']").exists());
    }
}
