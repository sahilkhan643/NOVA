package com.nova.images.controller;

import com.nova.catalog.dto.AdminProductResponse;
import com.nova.images.service.ProductImageAdminService;
import com.nova.images.dto.ProductImageStatusRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController
@RequestMapping("/api/v1/admin/products")
public class ProductImageAdminController {
    private final ProductImageAdminService images;

    public ProductImageAdminController(ProductImageAdminService images) { this.images = images; }

    @PostMapping(path = "/{productId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminProductResponse upload(@PathVariable Long productId,
                                       @RequestParam("file") MultipartFile file,
                                       @RequestParam("altText") @NotBlank @Size(max = 180) String altText,
                                       @RequestParam("sourceType") @NotBlank String sourceType,
                                       @RequestParam("sourceReference") @NotBlank @Size(max = 500) String sourceReference,
                                       @RequestParam("rightsConfirmed") boolean rightsConfirmed,
                                       @AuthenticationPrincipal Jwt jwt) {
        return images.upload(productId, file, altText, sourceType, sourceReference, rightsConfirmed,
                Long.parseLong(jwt.getSubject()));
    }

    @PatchMapping("/{productId}/image/status")
    public AdminProductResponse setVisibility(@PathVariable Long productId,
                                              @RequestBody ProductImageStatusRequest request) {
        if (request.visible() == null) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Choose image visibility");
        return images.setVisibility(productId, request.visible());
    }

    @PatchMapping("/{productId}/image/moderation")
    public AdminProductResponse moderate(@PathVariable Long productId,
                                         @RequestBody ProductImageStatusRequest request) {
        return images.moderate(productId, request.moderationStatus());
    }

    @DeleteMapping("/{productId}/image")
    public AdminProductResponse deleteImage(@PathVariable Long productId) {
        return images.deleteImage(productId);
    }
}
