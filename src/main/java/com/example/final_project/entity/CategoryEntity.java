package com.example.final_project.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Event category of an organization. */
@Entity
@Table(name = "category")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cate_id")
    private Integer categoryId;

    @Column(name = "cate_name", nullable = false)
    private String categoryName;

    // filled by the database default on insert
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // the column default fills it on insert; updates set it explicitly
    @Column(name = "update_at", insertable = false)
    private LocalDateTime updateAt;

    @Column(name = "created_by", nullable = false)
    private Integer createdBy;

    @Column(name = "org_id", nullable = false)
    private Integer orgId;
}
