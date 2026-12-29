package com.nova.images.service;

import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class R2LifecycleUnitTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    @Test
    void uploadsOnceAndReusesContentAddressedKey() {
        var sdk = mock(S3Client.class);
        var adapter = new R2ProductImageStorage("account", "access", "secret", "https://example.test",
                "public", "private", "https://media.example.test");
        ReflectionTestUtils.setField(adapter, "client", sdk);
        when(sdk.headObject(any(HeadObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(404).build())
                .thenReturn(HeadObjectResponse.builder().build());
        when(sdk.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(ListObjectsV2Response.builder().build());
        var file = new MockMultipartFile("file", "test.png", "image/png", PNG);
        var first = adapter.storePublicImage(file, "products");
        var second = adapter.storePublicImage(file, "products");
        assertEquals(first.objectKey(), second.objectKey());
        assertTrue(first.objectKey().matches("nova/products/[a-f0-9]{64}\\.png"));
        assertEquals("https://media.example.test/" + first.objectKey(), first.publicUrl());
        verify(sdk, times(1)).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void storageErrorsAreReportedWithoutCredentials() {
        var sdk = mock(S3Client.class);
        var adapter = new R2ProductImageStorage("account", "access", "secret", "https://example.test",
                "public", "private", "https://media.example.test");
        ReflectionTestUtils.setField(adapter, "client", sdk);
        when(sdk.headObject(any(HeadObjectRequest.class))).thenThrow(S3Exception.builder().statusCode(403).build());
        var error = assertThrows(ResponseStatusException.class, () ->
                adapter.storePublicImage(new MockMultipartFile("file", "test.png", "image/png", PNG), "products"));
        assertEquals(502, error.getStatusCode().value());
        assertFalse(error.getReason().contains("secret"));
        verify(sdk, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void deletingSharedProductImageLeavesObjectIntact() {
        String key = "nova/products/" + "a".repeat(64) + ".png";
        var product = new Product("test", "Test", "Brand", "category", "Description", null,
                BigDecimal.TEN, "INR", 10, "green");
        product.setProductImage("https://media.example.test/" + key, key, "Test", "SELLER_PROVIDED",
                "Test fixture", true, false, true, 1L);
        var products = mock(ProductRepository.class);
        var storage = mock(ProductImageStorage.class);
        when(products.findById(1L)).thenReturn(Optional.of(product));
        when(products.existsByImagePublicId(key)).thenReturn(true);
        when(storage.supportsDelete()).thenReturn(true);
        var service = new ProductImageAdminService(products, storage);
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.deleteImage(1L);
            verify(storage, never()).delete(any());
            for (var sync : TransactionSynchronizationManager.getSynchronizations()) sync.afterCommit();
            verify(storage, never()).delete(any());
            assertNull(product.getImagePublicId());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
