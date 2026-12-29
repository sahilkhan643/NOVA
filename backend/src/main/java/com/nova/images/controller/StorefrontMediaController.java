package com.nova.images.controller;

import com.nova.images.dto.StorefrontCampaignResponse;
import com.nova.images.service.MediaAssetService;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/storefront/campaigns")
public class StorefrontMediaController {
    private final MediaAssetService media;

    public StorefrontMediaController(MediaAssetService media) { this.media = media; }

    @GetMapping
    public List<StorefrontCampaignResponse> campaigns(@RequestParam String placement) {
        return switch (placement.strip().toLowerCase(Locale.ROOT)) {
            case "home" -> media.homepageCampaigns();
            case "beauty" -> media.beautyCampaigns();
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Placement must be home or beauty");
        };
    }
}
