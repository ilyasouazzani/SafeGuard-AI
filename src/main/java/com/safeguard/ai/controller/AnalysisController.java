package com.safeguard.ai.controller;

import com.safeguard.ai.dto.AnalysisRequest;
import com.safeguard.ai.dto.AnalysisResponse;
import com.safeguard.ai.service.AnalysisService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@CrossOrigin(origins = "*", maxAge = 3600)
public class AnalysisController {

    private final AnalysisService analysisService;

    /**
     * Analyze a message for phishing and social engineering risks
     *
     * @param request the analysis request containing message content and source ID
     * @return AnalysisResponse with risk score, detected flags, and recommendations
     */
    @PostMapping("/analyze")
    public ResponseEntity<AnalysisResponse> analyzeMessage(@Valid @RequestBody AnalysisRequest request) {
        log.info("Received analysis request from sourceId: {}", request.getSourceId());

        try {
            AnalysisResponse response = analysisService.analyzeMessage(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error analyzing message", e);
            throw e;
        }
    }

    /**
     * Health check endpoint
     *
     * @return simple health status
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("SafeGuard AI is running");
    }

    /**
     * Version endpoint
     *
     * @return API version
     */
    @GetMapping("/version")
    public ResponseEntity<String> version() {
        return ResponseEntity.ok("SafeGuard AI v1.0.0");
    }
}
