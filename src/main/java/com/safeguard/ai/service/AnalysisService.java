package com.safeguard.ai.service;

import com.safeguard.ai.dto.AnalysisRequest;
import com.safeguard.ai.dto.AnalysisResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisService {

    private final RestTemplate restTemplate;

    @Value("${safeguard.llm.endpoint:http://localhost:8000/api/analyze}")
    private String llmEndpoint;

    @Value("${safeguard.enable.ai:false}")
    private boolean enableAI;

    // Rule definitions
    private static final Map<String, Double> KEYWORD_WEIGHTS = Map.ofEntries(
            // Urgency patterns
            Map.entry("urgent", 0.15),
            Map.entry("immediately", 0.15),
            Map.entry("asap", 0.15),
            Map.entry("deadline", 0.12),
            Map.entry("act now", 0.18),
            Map.entry("limited time", 0.15),
            Map.entry("expires", 0.15),

            // Financial/Sensitive data requests
            Map.entry("credit card", 0.25),
            Map.entry("ssn", 0.30),
            Map.entry("password", 0.30),
            Map.entry("bank account", 0.25),
            Map.entry("wire transfer", 0.22),
            Map.entry("payment", 0.10),
            Map.entry("authorization", 0.12),
            Map.entry("verify account", 0.20),
            Map.entry("confirm identity", 0.20),

            // Social engineering
            Map.entry("click here", 0.10),
            Map.entry("open attachment", 0.15),
            Map.entry("confirm receipt", 0.12),
            Map.entry("unusual activity", 0.18),
            Map.entry("suspicious", 0.15),
            Map.entry("compromised", 0.18),
            Map.entry("congratulations", 0.08),
            Map.entry("won", 0.12),
            Map.entry("claim", 0.12),

            // Impersonation
            Map.entry("dear customer", 0.10),
            Map.entry("administrator", 0.12),
            Map.entry("support team", 0.08),
            Map.entry("from your bank", 0.20)
    );

    private static final Pattern SUSPICIOUS_URL_PATTERN = Pattern.compile(
            "(https?://[^\\s]+|bit\\.ly|tinyurl|shortened|click|verify|confirm)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"
    );

    public AnalysisResponse analyzeMessage(AnalysisRequest request) {
        long startTime = System.currentTimeMillis();
        String messageContent = request.getMessageContent().toLowerCase();

        log.info("Starting analysis for sourceId: {}", request.getSourceId());

        List<String> detectedFlags = new ArrayList<>();
        double riskScore = 0.0;

        // Rule-based detection
        riskScore += detectUrgency(messageContent, detectedFlags);
        riskScore += detectFinancialRequests(messageContent, detectedFlags);
        riskScore += detectSocialEngineering(messageContent, detectedFlags);
        riskScore += detectSuspiciousLinks(messageContent, detectedFlags);
        riskScore += detectSensitiveDataRequests(messageContent, detectedFlags);
        riskScore += detectEmailIndicators(messageContent, detectedFlags);

        // AI-based detection (optional)
        if (enableAI) {
            try {
                double aiScore = callExternalLLM(request.getMessageContent());
                riskScore = (riskScore + aiScore) / 2.0;
                detectedFlags.add("AI Analysis Performed");
            } catch (Exception e) {
                log.warn("AI analysis failed, using rule-based score only: {}", e.getMessage());
            }
        }

        // Normalize risk score
        riskScore = Math.min(riskScore, 1.0);
        riskScore = Math.max(riskScore, 0.0);

        String status = determineStatus(riskScore);
        String recommendation = generateRecommendation(riskScore, detectedFlags);

        long processingTime = System.currentTimeMillis() - startTime;

        log.info("Analysis complete for sourceId: {} | Risk Score: {:.2f} | Status: {} | ProcessingTime: {}ms",
                request.getSourceId(), riskScore, status, processingTime);

        return AnalysisResponse.builder()
                .riskScore(riskScore)
                .detectedFlags(detectedFlags)
                .recommendation(recommendation)
                .status(status)
                .sourceId(request.getSourceId())
                .analyzedAt(LocalDateTime.now())
                .processingTimeMs(processingTime)
                .build();
    }

    private double detectUrgency(String message, List<String> flags) {
        double score = 0.0;
        int matches = 0;

        for (String keyword : KEYWORD_WEIGHTS.keySet()) {
            if (keyword.contains("urgent") || keyword.contains("immediately") ||
                keyword.contains("asap") || keyword.contains("deadline") ||
                keyword.contains("act") || keyword.contains("limited") ||
                keyword.contains("expires")) {
                if (message.contains(keyword)) {
                    score += KEYWORD_WEIGHTS.get(keyword);
                    matches++;
                }
            }
        }

        if (matches > 0) {
            flags.add("Urgency Detected (" + matches + " indicators)");
        }

        return score;
    }

    private double detectFinancialRequests(String message, List<String> flags) {
        double score = 0.0;
        int matches = 0;

        for (String keyword : KEYWORD_WEIGHTS.keySet()) {
            if (keyword.contains("credit") || keyword.contains("ssn") ||
                keyword.contains("password") || keyword.contains("bank") ||
                keyword.contains("wire") || keyword.contains("payment") ||
                keyword.contains("authorization") || keyword.contains("verify") ||
                keyword.contains("confirm")) {
                if (message.contains(keyword)) {
                    score += KEYWORD_WEIGHTS.get(keyword);
                    matches++;
                }
            }
        }

        if (matches > 0) {
            flags.add("Financial/Sensitive Data Request (" + matches + " indicators)");
        }

        return score;
    }

    private double detectSocialEngineering(String message, List<String> flags) {
        double score = 0.0;
        int matches = 0;

        for (String keyword : KEYWORD_WEIGHTS.keySet()) {
            if (keyword.contains("click") || keyword.contains("attachment") ||
                keyword.contains("confirm") || keyword.contains("unusual") ||
                keyword.contains("suspicious") || keyword.contains("compromised") ||
                keyword.contains("congratulations") || keyword.contains("won") ||
                keyword.contains("claim") || keyword.contains("dear") ||
                keyword.contains("administrator")) {
                if (message.contains(keyword)) {
                    score += KEYWORD_WEIGHTS.get(keyword);
                    matches++;
                }
            }
        }

        if (matches > 0) {
            flags.add("Social Engineering Pattern (" + matches + " indicators)");
        }

        return score;
    }

    private double detectSuspiciousLinks(String message, List<String> flags) {
        Matcher matcher = SUSPICIOUS_URL_PATTERN.matcher(message);
        int urlCount = 0;
        while (matcher.find()) {
            urlCount++;
        }

        double score = 0.0;
        if (urlCount > 0) {
            score = Math.min(0.20 * urlCount, 0.30);
            flags.add("Suspicious Links Detected (" + urlCount + " URLs)");
        }

        return score;
    }

    private double detectSensitiveDataRequests(String message, List<String> flags) {
        boolean hasSensitiveRequest = message.contains("ssn") || message.contains("password") ||
                message.contains("credit card") || message.contains("bank account");

        if (hasSensitiveRequest) {
            flags.add("Sensitive Data Request");
            return 0.30;
        }

        return 0.0;
    }

    private double detectEmailIndicators(String message, List<String> flags) {
        Matcher emailMatcher = EMAIL_PATTERN.matcher(message);
        int emailCount = 0;
        while (emailMatcher.find()) {
            emailCount++;
        }

        double score = 0.0;
        if (emailCount > 2) {
            score = 0.10;
            flags.add("Multiple Email Addresses (" + emailCount + ")");
        }

        return score;
    }

    private String determineStatus(double riskScore) {
        if (riskScore < 0.3) {
            return "SAFE";
        } else if (riskScore < 0.7) {
            return "WARNING";
        } else {
            return "CRITICAL";
        }
    }

    private String generateRecommendation(double riskScore, List<String> flags) {
        if (riskScore < 0.3) {
            return "This message appears safe. No immediate action required.";
        } else if (riskScore < 0.7) {
            return "Exercise caution with this message. Verify sender identity before responding or clicking links. " +
                    "Do not share sensitive information.";
        } else {
            return "⚠️ HIGH RISK: This message exhibits strong phishing/social engineering indicators. " +
                    "DO NOT click links, open attachments, or provide sensitive information. " +
                    "Report this as suspicious to your email provider immediately.";
        }
    }

    /**
     * Placeholder for external LLM integration (Hugging Face, OpenAI, etc.)
     * To be implemented in production with actual API calls
     * @param text the message content
     * @return risk score from AI model
     */
    public double callExternalLLM(String text) {
        // TODO: Replace with actual LLM API call
        // Example implementation guide:
        // 1. Build request payload (text classification for phishing)
        // 2. Call LLM endpoint with RestTemplate or WebClient
        // 3. Parse response and extract confidence score
        // 4. Handle timeouts and errors gracefully

        log.debug("LLM call placeholder for text: {}", text.substring(0, Math.min(50, text.length())));

        // Mock response for now
        try {
            // String response = restTemplate.postForObject(llmEndpoint, request, String.class);
            // return parseAIResponse(response);
            return 0.0; // Placeholder return
        } catch (Exception e) {
            log.error("External LLM call failed", e);
            throw new RuntimeException("AI analysis service unavailable", e);
        }
    }
}
