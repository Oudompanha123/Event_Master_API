package com.example.final_project.repository;

import com.example.final_project.entity.AssetEntity;
import com.example.final_project.model.Asset;
import com.example.final_project.model.dto.request.AssetRequest;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface AssetRepository extends JpaRepository<AssetEntity, Integer> {

    // matches a name that starts with the term, or has a word starting with it
    String NAME_MATCH = """
        (asset_name ILIKE CONCAT(:assetName, '%') OR asset_name ILIKE CONCAT('% ', :assetName)
         OR asset_name ILIKE CONCAT('% ', :assetName, ' %'))
        """;

    // ---- queries ----

    @Query(nativeQuery = true, value = """
        SELECT * FROM asset WHERE org_id = :orgId ORDER BY update_at DESC LIMIT :limit OFFSET :offset
        """)
    List<AssetEntity> findPageByOrgId(@Param("orgId") Integer orgId, @Param("offset") Integer offset,
                                      @Param("limit") Integer limit);

    @Query(nativeQuery = true, value = "SELECT * FROM asset WHERE " + NAME_MATCH
            + " AND org_id = :orgId LIMIT :limit OFFSET :offset")
    List<AssetEntity> findPageByName(@Param("assetName") String assetName, @Param("orgId") Integer orgId,
                                     @Param("offset") Integer offset, @Param("limit") Integer limit);

    Optional<AssetEntity> findByAssetIdAndOrgId(Integer assetId, Integer orgId);

    // insert/update go through SQL so created_at/update_at keep using the database clock and defaults
    @Transactional
    @Query(nativeQuery = true, value = """
        INSERT INTO asset (asset_name, qty, unit, org_id)
        VALUES (:assetName, :qty, :unit, :orgId) RETURNING *
        """)
    AssetEntity insertRow(@Param("assetName") String assetName, @Param("qty") float qty,
                          @Param("unit") String unit, @Param("orgId") Integer orgId);

    @Transactional
    @Query(nativeQuery = true, value = """
        UPDATE asset SET asset_name = :assetName, unit = :unit, qty = :qty, update_at = current_timestamp
        WHERE asset_id = :id AND org_id = :orgId RETURNING *
        """)
    AssetEntity updateRow(@Param("id") Integer id, @Param("assetName") String assetName,
                          @Param("qty") float qty, @Param("unit") String unit, @Param("orgId") Integer orgId);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = "DELETE FROM asset WHERE asset_id = :id AND org_id = :orgId")
    void deleteAssetById(@Param("id") Integer id, @Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = "SELECT COUNT(*)::int FROM asset WHERE org_id = :orgId")
    Integer getTotalAssetRecords(@Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = "SELECT COUNT(*)::int FROM asset WHERE " + NAME_MATCH
            + " AND org_id = :orgId")
    Integer getTotalAssetRecordsFromSearch(@Param("assetName") String assetName, @Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = "SELECT asset_name FROM asset WHERE org_id = :orgId")
    List<String> getAllAssetNames(@Param("orgId") Integer orgId);

    // ---- methods the services call, returning the API model ----

    default List<Asset> findAllAssets(Integer offset, Integer limit, Integer orgId) {
        return findPageByOrgId(orgId, offset, limit).stream().map(AssetRepository::toModel).toList();
    }

    default List<Asset> getAllAssetsByName(String assetName, Integer offset, Integer limit, Integer orgId) {
        return findPageByName(assetName, orgId, offset, limit).stream().map(AssetRepository::toModel).toList();
    }

    default Asset findAssetById(Integer id, Integer orgId) {
        return findByAssetIdAndOrgId(id, orgId).map(AssetRepository::toModel).orElse(null);
    }

    default Asset insertAsset(AssetRequest assetRequest, Integer orgId) {
        return toModel(insertRow(assetRequest.getAssetName(), assetRequest.getQty(), assetRequest.getUnit(), orgId));
    }

    default Asset updateAsset(Integer id, AssetRequest assetRequest, Integer orgId) {
        return toModel(updateRow(id, assetRequest.getAssetName(), assetRequest.getQty(), assetRequest.getUnit(), orgId));
    }

    /** Entity → API model, as the old MyBatis mapper did (created_at keeps only the date). */
    private static Asset toModel(AssetEntity e) {
        if (e == null) return null;
        return new Asset(
                e.getAssetId(),
                e.getAssetName(),
                e.getQty() == null ? 0f : e.getQty().floatValue(),
                e.getUnit(),
                e.getCreatedAt() == null ? null : e.getCreatedAt().toLocalDate());
    }
}
