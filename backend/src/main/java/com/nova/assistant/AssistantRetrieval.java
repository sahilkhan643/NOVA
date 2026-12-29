package com.nova.assistant;

import com.nova.catalog.dto.ProductResponse;
import java.math.BigDecimal;
import java.util.List;

public interface AssistantRetrieval {
    List<ProductResponse> retrieve(String query, BigDecimal budget);
    ProductResponse byId(Long id);
}
