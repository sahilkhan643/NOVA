package com.nova.images.service;

import com.nova.auth.repository.UserAccountRepository;
import com.nova.catalog.repository.BrandRepository;
import com.nova.catalog.repository.CategoryRepository;
import com.nova.catalog.repository.ProductRepository;
import com.nova.images.entity.MediaAsset;
import com.nova.images.repository.MediaAssetRepository;
import com.nova.reviews.repository.ReviewRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MediaAssetRollbackSafetyTest {
    @Test
    void moderationAndReplacementRetainObjectsForLaterReview() {
        @SuppressWarnings("unchecked")
        ObjectProvider<MediaObjectStorage> provider = mock(ObjectProvider.class);
        MediaObjectStorage storage = mock(MediaObjectStorage.class);
        when(provider.getIfAvailable()).thenReturn(storage);
        var assets = mock(MediaAssetRepository.class);
        var oldObject = new MediaObjectStorage.StoredObject("public", "nova/categories/" + "a".repeat(64) + ".png",
                "https://media.example.test/old", "image/png", 8, "a".repeat(64));
        var newObject = new MediaObjectStorage.StoredObject("public", "nova/categories/" + "b".repeat(64) + ".png",
                "https://media.example.test/new", "image/png", 8, "b".repeat(64));
        var old = new MediaAsset("CATEGORY_IMAGE", "1", null, oldObject, "Old", null, null,
                "LICENSED_ILLUSTRATIVE", "test", true, "APPROVED", 0, 1L);
        var current = new MediaAsset("CATEGORY_IMAGE", "1", null, newObject, "New", null, null,
                "LICENSED_ILLUSTRATIVE", "test", true, "PENDING", 0, 1L);
        ReflectionTestUtils.setField(old, "id", 1L);
        ReflectionTestUtils.setField(current, "id", 2L);
        when(assets.findById(2L)).thenReturn(Optional.of(current));
        when(assets.findAllByAssetTypeAndOwnerKeyAndModerationStatusOrderBySortOrderAscIdAsc(
                "CATEGORY_IMAGE", "1", "APPROVED")).thenReturn(List.of(old));
        var service = new MediaAssetService(provider, assets, mock(CategoryRepository.class),
                mock(BrandRepository.class), mock(ReviewRepository.class),
                mock(UserAccountRepository.class), mock(ProductRepository.class));
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.moderate(2L, "APPROVED");
            org.junit.jupiter.api.Assertions.assertEquals("HIDDEN", old.getModerationStatus());
            service.moderate(2L, "REJECTED");
            org.junit.jupiter.api.Assertions.assertEquals("REJECTED", current.getModerationStatus());
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
            verify(storage, never()).deleteObject(any());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void retainsContentAddressedObjectWhenDatabaseTransactionRollsBack() {
        @SuppressWarnings("unchecked")
        ObjectProvider<MediaObjectStorage> storageProvider = mock(ObjectProvider.class);
        MediaObjectStorage storage = mock(MediaObjectStorage.class);
        MediaAssetRepository assets = mock(MediaAssetRepository.class);
        when(storageProvider.getIfAvailable()).thenReturn(storage);
        when(storage.storePublicImage(any(), any())).thenReturn(new MediaObjectStorage.StoredObject(
                "nova-assets", "nova/banners/homepage/" + "a".repeat(64) + ".png",
                "https://media.example.test/nova/banners/homepage/" + "a".repeat(64) + ".png",
                "image/png", 8, "a".repeat(64)));
        when(assets.save(any(MediaAsset.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MediaAssetService service = new MediaAssetService(storageProvider, assets,
                mock(CategoryRepository.class), mock(BrandRepository.class), mock(ReviewRepository.class),
                mock(UserAccountRepository.class), mock(ProductRepository.class));
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.uploadPublic("HOMEPAGE_PROMOTION", "home",
                    new MockMultipartFile("file", "test.png", "image/png",
                            new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10}),
                    "NOVA test artwork", "Rollback test", null,
                    "LICENSED_ILLUSTRATIVE", "NOVA local test fixture", true, 0, 1L);

            List<TransactionSynchronization> synchronizations =
                    TransactionSynchronizationManager.getSynchronizations();
            synchronizations.forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

            verify(storage).storePublicImage(any(), any());
            verify(storage, never()).deleteObject(any());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
