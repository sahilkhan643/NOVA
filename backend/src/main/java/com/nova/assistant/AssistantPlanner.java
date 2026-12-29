package com.nova.assistant;

import com.nova.ai.service.AiHttpClientFactory;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class AssistantPlanner {
    private static final Set<String> ALLOWED = Set.of("search", "budget", "compare", "availability",
            "history", "order", "cart", "add");
    private final RestClient client;
    private final String token;

    public AssistantPlanner(AiHttpClientFactory factory, @Value("${nova.ai.base-url}") String url,
                            @Value("${NOVA_AI_INTERNAL_TOKEN:}") String token,
                            @Value("${NOVA_ASSISTANT_TIMEOUT_SECONDS:6}") int timeoutSeconds) {
        this.client = factory.create(url, timeoutSeconds);
        this.token = token;
    }

    // Only a bounded intent crosses the trust boundary. The provider cannot execute tools.
    public String intent(String message, String previous, String fallback) {
        if (token == null || token.length() < 32) return fallback;
        try {
            var plan = client.post().uri("/api/v1/chat/plan")
                    .header("Authorization", "Bearer " + token)
                    .body(new AssistantTypes.PlanRequest(message, previous == null ? "" : previous))
                    .retrieve().body(AssistantTypes.Plan.class);
            return plan != null && plan.intent() != null && ALLOWED.contains(plan.intent()) ? plan.intent() : fallback;
        } catch (RestClientException | IllegalArgumentException failure) {
            return fallback;
        }
    }
}
