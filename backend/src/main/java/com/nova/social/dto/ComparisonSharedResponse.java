package com.nova.social.dto;

import com.nova.catalog.dto.ProductResponse;
import java.time.Instant;
import java.util.List;

public record ComparisonSharedResponse(List<ProductResponse> products, Instant expiresAt) {}
