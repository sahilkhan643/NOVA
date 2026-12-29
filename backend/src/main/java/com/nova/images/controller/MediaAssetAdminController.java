package com.nova.images.controller;

import com.nova.images.dto.MediaAssetResponse;
import com.nova.images.dto.MediaModerationRequest;
import com.nova.images.service.MediaAssetService;
import com.nova.images.service.R2ProductImageStorage;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/media")
public class MediaAssetAdminController {
    private final MediaAssetService media;
    private final ObjectProvider<R2ProductImageStorage> r2Storage;

    public MediaAssetAdminController(MediaAssetService media, ObjectProvider<R2ProductImageStorage> r2Storage) {
        this.media = media;
        this.r2Storage = r2Storage;
    }

    @GetMapping("/storage-usage")
    public R2ProductImageStorage.StorageUsage storageUsage() {
        R2ProductImageStorage storage = r2Storage.getIfAvailable();
        if (storage == null) throw new org.springframework.web.server.ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "R2 storage is not enabled on this server");
        return storage.storageUsage();
    }

    @GetMapping("/pending")
    public List<MediaAssetResponse> pending() { return media.pendingAssets(); }

    @PostMapping(path = "/{assetType}/{ownerKey}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MediaAssetResponse upload(@PathVariable String assetType, @PathVariable String ownerKey,
                                     @RequestParam("file") MultipartFile file,
                                     @RequestParam("altText") String altText,
                                     @RequestParam(value = "title", required = false) String title,
                                     @RequestParam(value = "targetUrl", required = false) String targetUrl,
                                     @RequestParam("sourceType") String sourceType,
                                     @RequestParam("sourceReference") String sourceReference,
                                     @RequestParam("rightsConfirmed") boolean rightsConfirmed,
                                     @RequestParam(value = "sortOrder", defaultValue = "0") int sortOrder,
                                     @AuthenticationPrincipal Jwt jwt) {
        if (sortOrder < 0 || sortOrder > 10000) throw new org.springframework.web.server.ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Sort order must be between 0 and 10000");
        return media.uploadPublic(assetType, ownerKey, file, altText, title, targetUrl,
                sourceType, sourceReference, rightsConfirmed, sortOrder, Long.parseLong(jwt.getSubject()));
    }

    @PatchMapping("/{assetId}/status")
    public MediaAssetResponse moderate(@PathVariable long assetId, @RequestBody MediaModerationRequest request) {
        return media.moderate(assetId, request.status());
    }

    @DeleteMapping("/{assetId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long assetId) { media.deleteHiddenAsset(assetId); }
}
