package com.nova.assistant;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
public class AssistantCapabilitiesController {
    private final boolean enabled;
    public AssistantCapabilitiesController(@Value("${nova.assistant.enabled:false}") boolean enabled) {
        this.enabled = enabled;
    }
    @GetMapping("/api/v1/assistant/capabilities")
    public Map<String,Boolean> capabilities() { return Map.of("enabled",enabled); }
}
