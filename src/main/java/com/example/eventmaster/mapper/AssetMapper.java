package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.Asset;
import com.example.eventmaster.entity.AssetEntity;
import com.example.eventmaster.repository.projection.AssetRow;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;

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

    /** Same mapping as {@link #toModel(AssetEntity)}, for an INSERT/UPDATE ... RETURNING row. */
    public static Asset toModel(AssetRow r) {
        if (r == null) return null;
        return new Asset(
                r.getAssetId(),
                r.getAssetName(),
                r.getQty() == null ? 0f : r.getQty().floatValue(),
                r.getUnit(),
                toLocalDate(r.getCreatedAt()));
    }

    private static LocalDate toLocalDate(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp ts) return ts.toLocalDateTime().toLocalDate();
        if (value instanceof LocalDateTime ldt) return ldt.toLocalDate();
        throw new IllegalStateException("Unexpected created_at type: " + value.getClass());
    }
}
