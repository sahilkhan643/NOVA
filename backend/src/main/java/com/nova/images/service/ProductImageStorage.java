package com.nova.images.service;

import org.springframework.web.multipart.MultipartFile;

/** Server-side storage contract for admin-approved public product images. */
public interface ProductImageStorage {
    UploadedImage upload(MultipartFile file, long productId);

    default boolean supportsDelete() { return false; }

    default void delete(String publicId) {
        throw new UnsupportedOperationException("This image provider does not support managed deletion");
    }

    record UploadedImage(String secureUrl, String publicId) {}
}
