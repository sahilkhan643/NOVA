package com.nova.assistant;

import com.nova.assistant.AssistantTypes.*;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import tools.jackson.databind.ObjectMapper;

@RestController
@ConditionalOnProperty(name="nova.assistant.enabled", havingValue="true")
public class AssistantController {
    private final AssistantService service;
    private final AssistantPlanner planner;
    private final ObjectMapper json;
    public AssistantController(AssistantService service, AssistantPlanner planner, ObjectMapper json) {
        this.service=service; this.planner=planner; this.json=json;
    }


    private Long user(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }
    @PostMapping("/api/v1/users/me/assistant/conversations")
    public AssistantTypes.Thread create(@AuthenticationPrincipal Jwt jwt) { return service.create(user(jwt)); }
    @GetMapping("/api/v1/users/me/assistant/conversations")
    public List<AssistantTypes.Thread> list(@AuthenticationPrincipal Jwt jwt) { return service.threads(user(jwt)); }
    @GetMapping("/api/v1/users/me/assistant/conversations/{id}")
    public List<HistoryMessage> messages(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.historyWithProducts(user(jwt),id);
    }

    @PostMapping(value="/api/v1/users/me/assistant/conversations/{id}/messages", produces=MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> send(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                                     @Valid @RequestBody MessageRequest request) {
        Long user = user(jwt);
        var history = service.messages(user,id);
        String message = request.message().trim();
        String rule = AssistantService.intent(message);
        String proposed = AssistantService.injection(message) || !Set.of("search","budget","compare","availability").contains(rule) ? rule : planner.intent(message,
                history.isEmpty() ? "" : "search", rule);
        Reply reply = service.respond(user,id,message,proposed);
        StreamingResponseBody stream = output -> {
            event(output,"metadata",Map.of("products",reply.products(),"followups",reply.followups(),
                    "mode",reply.mode(),"confirmationId",reply.confirmationId() == null ? "" : reply.confirmationId().toString()));
            // Stream the validated catalogue response. No unverified provider text is sent to customers.
            String text = reply.text();
            for (int start=0; start<text.length();) {
                int end = text.offsetByCodePoints(start, Math.min(24,text.codePointCount(start,text.length())));
                event(output,"text",Map.of("delta",text.substring(start,end)));
                start=end;
            }
            event(output,"done",Map.of());
        };
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Accel-Buffering","no").body(stream);
    }

    private void event(java.io.OutputStream output, String type, Object value) throws java.io.IOException {
        String data = "event: " + type + "\ndata: " + json.writeValueAsString(value) + "\n\n";
        output.write(data.getBytes(StandardCharsets.UTF_8)); output.flush();
    }

    @PostMapping("/api/v1/users/me/assistant/conversations/{id}/confirmations/{confirmation}")
    public ResponseEntity<Void> confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @PathVariable UUID confirmation, @Valid @RequestBody ConfirmationRequest request) {
        service.confirm(user(jwt),id,confirmation,request.confirmed());
        return ResponseEntity.noContent().build();
    }
}
