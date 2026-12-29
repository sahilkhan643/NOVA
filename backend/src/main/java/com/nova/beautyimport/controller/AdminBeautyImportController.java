package com.nova.beautyimport.controller;

import com.nova.beautyimport.dto.BeautyImportApprovalRequest;
import com.nova.beautyimport.dto.BeautyImportBatchRequest;
import com.nova.beautyimport.dto.BeautyImportBatchResponse;
import com.nova.beautyimport.dto.BeautyImportItemResponse;
import com.nova.beautyimport.service.BeautyImportService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/beauty-import")
public class AdminBeautyImportController {
    private final BeautyImportService imports;

    public AdminBeautyImportController(BeautyImportService imports) { this.imports = imports; }

    @GetMapping("/batches")
    public List<BeautyImportBatchResponse> batches() { return imports.batches(); }

    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    public BeautyImportBatchResponse stage(@Valid @RequestBody BeautyImportBatchRequest request,
                                           @AuthenticationPrincipal Jwt jwt) {
        return imports.stage(request, Long.parseLong(jwt.getSubject()));
    }

    @GetMapping("/batches/{batchId}/items")
    public List<BeautyImportItemResponse> items(@PathVariable long batchId) { return imports.items(batchId); }

    @PostMapping("/batches/{batchId}/items/{itemId}/approve")
    public BeautyImportItemResponse approve(@PathVariable long batchId, @PathVariable long itemId,
                                            @Valid @RequestBody BeautyImportApprovalRequest request,
                                            @AuthenticationPrincipal Jwt jwt) {
        return imports.approve(batchId, itemId, request, Long.parseLong(jwt.getSubject()));
    }

    @PostMapping("/batches/{batchId}/items/{itemId}/reject")
    public BeautyImportItemResponse reject(@PathVariable long batchId, @PathVariable long itemId,
                                           @AuthenticationPrincipal Jwt jwt) {
        return imports.reject(batchId, itemId, Long.parseLong(jwt.getSubject()));
    }
}
