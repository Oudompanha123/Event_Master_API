package com.example.eventmaster.repository.projection;

/** Category row with the creator's name (list view). */
public interface CategoryWithCreatorView {
    Integer getCategoryId();
    String getCategoryName();
    Object getCreatedAt(); // Timestamp or LocalDateTime, depending on the JDBC/Hibernate mapping
    String getCreatedBy();
}
