package com.nova.social.controller;

import com.nova.social.dto.ComparisonShareCreateRequest;
import com.nova.social.dto.ComparisonShareCreatedResponse;
import com.nova.social.dto.ComparisonSharedResponse;
import com.nova.social.dto.ComparisonShareLinkResponse;
import com.nova.social.service.ComparisonShareService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/comparison/shares")
public class ComparisonShareController {
    private final ComparisonShareService shares;
    public ComparisonShareController(ComparisonShareService shares) { this.shares = shares; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ComparisonShareCreatedResponse create(@AuthenticationPrincipal Jwt jwt,
                                                @Valid @RequestBody ComparisonShareCreateRequest request) {
        return shares.create(Long.parseLong(jwt.getSubject()), request);
    }

    @GetMapping
    public java.util.List<ComparisonShareLinkResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return shares.list(Long.parseLong(jwt.getSubject()));
    }

    @GetMapping("/{token}")
    public ComparisonSharedResponse get(@PathVariable String token) { return shares.get(token); }

    @DeleteMapping("/{shareId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable Long shareId) {
        shares.revoke(Long.parseLong(jwt.getSubject()), shareId);
    }
}
