package com.nova.images.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class R2ProductImageStorageTest {
    private final R2ProductImageStorage storage = new R2ProductImageStorage("", "", "", "",
            "public-test", "private-test", "");

    @Test
    void rejectsUnknownMediaNamespacesBeforeAnyStorageCall() {
        MockMultipartFile image = new MockMultipartFile("file", "image.png", "image/png",
                new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> storage.storePublicImage(image, "unlisted-namespace"));
        assertEquals(400, error.getStatusCode().value());
    }

    @Test
    void rejectsFilesWithoutImageSignaturesBeforeAnyStorageCall() {
        MockMultipartFile text = new MockMultipartFile("file", "image.png", "image/png",
                "this is not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> storage.storePublicImage(text, "category-images"));
        assertEquals(400, error.getStatusCode().value());
    }

    @Test
    void rejectsImagesAboveTheConfiguredFiveMegabyteLimitBeforeAnyStorageCall() {
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        MockMultipartFile image = new MockMultipartFile("file", "large.png", "image/png", oversized);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> storage.storePublicImage(image, "products"));
        assertEquals(400, error.getStatusCode().value());
    }

    @Test
    void privateDocumentsFailClosedWhenNoPrivateBucketIsConfigured() {
        R2ProductImageStorage publicOnly = new R2ProductImageStorage("account", "access", "secret",
                "https://account.r2.cloudflarestorage.com", "nova-assets", "", "https://media.example.test");
        MockMultipartFile pdf = new MockMultipartFile("file", "document.pdf", "application/pdf",
                "%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> publicOnly.storePrivateDocument(pdf, 42));
        assertEquals(503, error.getStatusCode().value());
    }

    @Test
    void storageMetricsFailClosedWhenR2IsNotConfigured() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, storage::storageUsage);
        assertEquals(503, error.getStatusCode().value());
    }

    @Test
    void readOnlyStorageRejectsAllMutationsAndPrivateLinks() {
        R2ProductImageStorage preview = new R2ProductImageStorage("", "", "", "", "", "", "");
        ReflectionTestUtils.setField(preview, "readOnly", true);
        assertEquals(false, preview.supportsDelete());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> preview.storePublicImage(null, "products")).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> preview.storePrivateDocument(null, 1)).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> preview.deleteObject("test")).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> preview.privateDownloadUrl("test", java.time.Duration.ofMinutes(1))).getStatusCode().value());
    }
}
