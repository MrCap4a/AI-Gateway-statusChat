package ru.ncfu.status.client;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"llm.active-provider=gigachat", "gigachat.authorization-key="})
@AutoConfigureMockMvc
class GigaChatFallbackTest {
    @Autowired private MockMvc http;

    @Test
    void usesFallbackWithoutKey() throws Exception {
        http.perform(post("/api/status/explain")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"IN_REVIEW\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("IN_REVIEW"))
            .andExpect(jsonPath("$.explanation").value("Заявление находится на рассмотрении."))
            .andExpect(jsonPath("$.fallback").value(true));
    }
}
