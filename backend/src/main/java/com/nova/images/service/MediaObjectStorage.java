package com.nova.images.service;

import java.time.Duration;
import org.springframework.web.multipart.MultipartFile;

/** Optional object-storage contract for non-product media and private documents. */
public interface MediaObjectStorage {
    StoredObject storePublicImage(MultipartFile file, String namespace);
    StoredObject storePrivateDocument(MultipartFile file, long ownerUserId);
    String privateDownloadUrl(String objectKey, Duration lifetime);
    byte[] readPublicImage(String objectKey);
    void deleteObject(String objectKey);

    record StoredObject(String bucket, String objectKey, String publicUrl, String contentType,
                        long byteSize, String sha256) {}
}
