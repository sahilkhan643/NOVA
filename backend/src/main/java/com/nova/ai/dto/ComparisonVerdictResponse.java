package com.nova.ai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

public record ComparisonVerdictResponse(String summary, @JsonInclude(JsonInclude.Include.ALWAYS) Long recommendedProductId, String reason,
                                       String modelVersion, List<String> limitations) {}
