package com.nova.images.repository;

import com.nova.images.entity.MediaAsset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long> {
    Optional<MediaAsset> findFirstByAssetTypeAndOwnerKeyAndModerationStatusOrderByIdDesc(
            String assetType, String ownerKey, String moderationStatus);

    List<MediaAsset> findAllByAssetTypeAndOwnerKeyInAndModerationStatusOrderByIdDesc(
            String assetType, Collection<String> ownerKeys, String moderationStatus);

    List<MediaAsset> findAllByAssetTypeAndOwnerKeyAndModerationStatusOrderBySortOrderAscIdAsc(
            String assetType, String ownerKey, String moderationStatus);

    List<MediaAsset> findAllByAssetTypeAndModerationStatusOrderBySortOrderAscIdDesc(
            String assetType, String moderationStatus);

    List<MediaAsset> findAllByAssetTypeAndModerationStatusOrderByCreatedAtDesc(
            String assetType, String moderationStatus);

    List<MediaAsset> findAllByAssetTypeAndModerationStatusOrderByCreatedAtAsc(
            String assetType, String moderationStatus);

    List<MediaAsset> findAllByModerationStatusOrderByCreatedAtAsc(String moderationStatus);

    List<MediaAsset> findAllByAssetTypeAndOwnerKeyAndOwnerUserIdOrderByIdAsc(
            String assetType, String ownerKey, Long ownerUserId);

    List<MediaAsset> findAllByAssetTypeAndOwnerKeyOrderByIdAsc(String assetType, String ownerKey);

    List<MediaAsset> findAllByAssetTypeAndOwnerUserIdOrderByCreatedAtDesc(
            String assetType, Long ownerUserId);

    Optional<MediaAsset> findByIdAndAssetTypeAndOwnerUserId(Long id, String assetType, Long ownerUserId);

    boolean existsByObjectKeyAndIdNot(String objectKey, Long id);
    boolean existsByAssetTypeAndOwnerKey(String assetType, String ownerKey);
    long countByModerationStatus(String moderationStatus);

    long countByAssetTypeAndOwnerKeyAndOwnerUserId(String assetType, String ownerKey, Long ownerUserId);
}
