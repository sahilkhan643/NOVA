package com.nova.ai.controller;

import com.nova.ai.dto.AdvisorRequest;
import com.nova.ai.dto.AdvisorResponse;
import com.nova.ai.service.AdvisorClient;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai/advisor")
public class AdvisorController {
    private final AdvisorClient advisor;

    public AdvisorController(AdvisorClient advisor) {
        this.advisor = advisor;
    }

    @PostMapping("/recommendations")
    public AdvisorResponse recommend(@Valid @RequestBody AdvisorRequest request) {
        return advisor.recommend(request);
    }
}
