package com.nova.images.controller;

import com.nova.images.service.MediaAssetService;
import com.nova.images.service.MediaObjectStorage;
import com.nova.catalog.repository.ProductRepository;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/media/public")
public class PublicCatalogueImageController {
    private final MediaAssetService media;
    private final ProductRepository products;
    private final ObjectProvider<MediaObjectStorage> storage;

    public PublicCatalogueImageController(MediaAssetService media, ProductRepository products,
                                         ObjectProvider<MediaObjectStorage> storage) {
        this.media = media;
        this.products = products;
        this.storage = storage;
    }

    @GetMapping("/products/{id}")
    public ResponseEntity<byte[]> productImage(@PathVariable long id) {
        var product = products.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String key = product.getImagePublicId();
        if (!product.isActive() || !"ACTIVE".equals(product.getImageStatus())
                || !"APPROVED".equals(product.getImageModerationStatus())
                || key == null || !key.matches("nova/products/[a-f0-9]{64}\\.(png|jpg|webp)")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        var store = storage.getIfAvailable();
        if (store == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        String contentType = key.endsWith(".png") ? "image/png" : key.endsWith(".jpg") ? "image/jpeg" : "image/webp";
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(store.readPublicImage(key));
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> image(@PathVariable long id) {
        MediaAssetService.PublicImage image = media.readCatalogueImage(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(image.bytes());
    }
}
