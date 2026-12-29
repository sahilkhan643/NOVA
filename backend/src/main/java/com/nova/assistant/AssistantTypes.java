package com.nova.assistant;

import com.nova.catalog.dto.ProductResponse;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AssistantTypes {
    private AssistantTypes() {}
    public record MessageRequest(@NotBlank @Size(max = 1200) String message) {}
    public record ConfirmationRequest(@AssertTrue boolean confirmed) {}
    public record Thread(UUID id, String title, Instant updatedAt) {}
    public record Message(long id, String role, String content, List<Long> productIds, Instant createdAt) {}
    public record HistoryMessage(long id, String role, String content, List<ProductResponse> products, Instant createdAt) {}
    public record Reply(String text, List<ProductResponse> products, List<String> followups,
                        UUID confirmationId, String mode) {}
    public record Plan(String intent) {}
    public record PlanRequest(String message, String previousIntent) {}
}
