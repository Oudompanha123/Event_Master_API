package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.Asset;
import com.example.eventmaster.entity.AssetEntity;

/** Asset entity to API model. */
public final class AssetMapper {

    private AssetMapper() {
    }

    /** Entity → API model, as the old MyBatis mapper did (created_at keeps only the date). */
    public static Asset toModel(AssetEntity e) {
        if (e == null) return null;
        return new Asset(
                e.getAssetId(),
                e.getAssetName(),
                e.getQty() == null ? 0f : e.getQty().floatValue(),
                e.getUnit(),
                e.getCreatedAt() == null ? null : e.getCreatedAt().toLocalDate());
    }
}
