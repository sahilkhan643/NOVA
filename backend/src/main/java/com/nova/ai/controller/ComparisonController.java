package com.nova.ai.controller;

import com.nova.ai.dto.ComparisonVerdictRequest;
import com.nova.ai.dto.ComparisonVerdictResponse;
import com.nova.ai.service.ComparisonAdvisorClient;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/comparison")
public class ComparisonController {
    private final ComparisonAdvisorClient advisor;

    public ComparisonController(ComparisonAdvisorClient advisor) { this.advisor = advisor; }

    @PostMapping("/verdict")
    @ResponseStatus(HttpStatus.OK)
    public ComparisonVerdictResponse verdict(@Valid @RequestBody ComparisonVerdictRequest request) {
        return advisor.compare(request);
    }
}
