package ru.ncfu.status.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "llm.active-provider=internal")
@AutoConfigureMockMvc
class StatusExplanationHttpTest {
    @Autowired
    private MockMvc http;

    @Test
    void returnsGeneratedExplanation() throws Exception {
        http.perform(post("/api/status/explain")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_REVIEW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.explanation").value("Ваше заявление сейчас рассматривают. Решение пока не принято."))
                .andExpect(jsonPath("$.fallback").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RECEIVED", "IN_REVIEW", "NEEDS_DOCUMENTS", "APPROVED", "REJECTED"})
    void explainsEveryStatus(String code) throws Exception {
        http.perform(post("/api/status/explain")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + code + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(code))
                .andExpect(jsonPath("$.explanation").isNotEmpty())
                .andExpect(jsonPath("$.fallback").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":null}", "{\"status\":\"UNKNOWN\"}",
            "{\"status\":0}", "{\"status\":\"REJECTED\",\"fullName\":\"Иван Иванов\"}"})
    void rejectsInvalidInput(String json) throws Exception {
        http.perform(post("/api/status/explain")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }
}
