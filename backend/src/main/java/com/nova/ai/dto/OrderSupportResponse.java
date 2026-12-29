package com.nova.ai.dto;

import java.util.List;

public record OrderSupportResponse(String answer, boolean needsHumanSupport, List<String> evidence,
                                   List<String> limitations, String modelVersion) {}
