package com.safeguard.ai.controller;

import com.safeguard.ai.dto.AnalysisRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AnalysisControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testAnalyzeSafeMessage() throws Exception {
        AnalysisRequest request = AnalysisRequest.builder()
                .messageContent("Hi, how are you today?")
                .sourceId("test-001")
                .build();

        mockMvc.perform(post("/api/v1/analyze")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SAFE"))
                .andExpect(jsonPath("$.riskScore").isNumber())
                .andExpect(jsonPath("$.riskScore", lessThan(0.3)))
                .andExpect(jsonPath("$.detectedFlags").isArray());
    }

    @Test
    void testAnalyzePhishingMessage() throws Exception {
        AnalysisRequest request = AnalysisRequest.builder()
                .messageContent("URGENT: Verify your credit card immediately! Click here: bit.ly/verify")
                .sourceId("test-phishing-001")
                .build();

        mockMvc.perform(post("/api/v1/analyze")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", anyOf(equalTo("WARNING"), equalTo("CRITICAL"))))
                .andExpect(jsonPath("$.riskScore").isNumber())
                .andExpect(jsonPath("$.riskScore", greaterThan(0.3)))
                .andExpect(jsonPath("$.detectedFlags", hasItems(
                        containsString("Urgency"),
                        containsString("Financial"))));
    }

    @Test
    void testAnalyzeWithValidation() throws Exception {
        AnalysisRequest invalidRequest = AnalysisRequest.builder()
                .messageContent("")  // Empty content
                .sourceId("test-002")
                .build();

        mockMvc.perform(post("/api/v1/analyze")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void testHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("SafeGuard AI is running"));
    }

    @Test
    void testVersionEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/version"))
                .andExpect(status().isOk())
                .andExpect(content().string("SafeGuard AI v1.0.0"));
    }
}
