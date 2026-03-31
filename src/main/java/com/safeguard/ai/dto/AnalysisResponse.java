package com.safeguard.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisResponse {

    private double riskScore;

    private List<String> detectedFlags;

    private String recommendation;

    private String status; // SAFE, WARNING, CRITICAL

    private String sourceId;

    private LocalDateTime analyzedAt;

    private long processingTimeMs;
}
