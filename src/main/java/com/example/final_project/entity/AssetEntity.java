package com.example.final_project.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Stock item owned by an organization. */
@Entity
@Table(name = "asset")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "asset_id")
    private Integer assetId;

    @Column(name = "asset_name", nullable = false)
    private String assetName;

    @Column(name = "qty", nullable = false)
    private BigDecimal qty;

    @Column(name = "unit", nullable = false)
    private String unit;

    // filled by the database default on insert
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // the column default fills it on insert; updates set it explicitly
    @Column(name = "update_at", insertable = false)
    private LocalDateTime updateAt;

    @Column(name = "org_id", nullable = false)
    private Integer orgId;
}
