package com.nova.assistant;

import com.nova.ai.service.AiHttpClientFactory;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AssistantPlannerTest {
    @Test void unavailablePlannerUsesLocalIntent() {
        var factory = mock(AiHttpClientFactory.class);
        var client = mock(RestClient.class);
        when(factory.create("http://internal", 6)).thenReturn(client);
        when(client.post()).thenThrow(new RestClientException("unavailable"));
        var planner = new AssistantPlanner(factory, "http://internal", "a".repeat(32), 6);
        assertEquals("budget", planner.intent("milk under 100", "", "budget"));
    }

    @Test void missingInternalTokenSkipsNetwork() {
        var factory = mock(AiHttpClientFactory.class);
        var client = mock(RestClient.class);
        when(factory.create("http://internal", 6)).thenReturn(client);
        var planner = new AssistantPlanner(factory, "http://internal", "", 6);
        assertEquals("search", planner.intent("milk", "", "search"));
        verifyNoInteractions(client);
    }
}
