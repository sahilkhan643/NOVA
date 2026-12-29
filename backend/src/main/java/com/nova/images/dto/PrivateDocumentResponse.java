package com.nova.images.dto;

import com.nova.images.entity.MediaAsset;
import java.time.Instant;

public record PrivateDocumentResponse(Long id, String title, String contentType, long byteSize,
                                      Instant createdAt) implements java.io.Serializable {
    public static PrivateDocumentResponse from(MediaAsset asset) {
        return new PrivateDocumentResponse(asset.getId(), asset.getTitle(), asset.getContentType(),
                asset.getByteSize(), asset.getCreatedAt());
    }
}
