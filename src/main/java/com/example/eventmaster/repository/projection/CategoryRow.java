package com.example.eventmaster.repository.projection;

/**
 * Category row returned by INSERT/UPDATE ... RETURNING. A projection, not the entity, for the
 * same reason as {@link AssetRow}.
 */
public interface CategoryRow {
    Integer getCategoryId();
    String getCategoryName();
    Object getCreatedAt(); // Timestamp or LocalDateTime, depending on the JDBC/Hibernate mapping
    Integer getCreatedBy();
}
