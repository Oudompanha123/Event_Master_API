package com.example.eventmaster.repository.projection;

import java.math.BigDecimal;

/**
 * Asset row returned by INSERT/UPDATE ... RETURNING. A projection, not the entity: mapped to an
 * entity, Hibernate would hand back an instance already cached in the persistence context and
 * ignore the returned row (stale values inside a transaction).
 */
public interface AssetRow {
    Integer getAssetId();
    String getAssetName();
    BigDecimal getQty();
    String getUnit();
    Object getCreatedAt(); // Timestamp or LocalDateTime, depending on the JDBC/Hibernate mapping
}
