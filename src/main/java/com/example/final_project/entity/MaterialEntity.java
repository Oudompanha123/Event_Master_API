package com.example.final_project.entity;

import com.alibaba.fastjson2.JSONObject;
import com.example.final_project.model.constant.Status;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Material needed for an event, with a handler and supporters. */
@Entity
@Table(name = "material")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MaterialEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "material_id")
    private Integer materialId;

    @Column(name = "material_name", nullable = false)
    private String materialName;

    @Column(name = "qty", nullable = false)
    private BigDecimal qty;

    /** Amount still to get. Nothing reads it yet; it is set to qty on create. */
    @Column(name = "to_get", nullable = false)
    private BigDecimal toGet;

    @Column(name = "unit", nullable = false)
    private String unit;

    @Column(name = "remark")
    private String remark;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    // filled by the database default on insert
    @Column(name = "assign_date", insertable = false, updatable = false)
    private LocalDateTime assignDate;

    @Column(name = "due_date")
    private LocalDateTime dueDate;

    @Column(name = "handler_id")
    private Integer handlerId;

    /** {"data": [{"id", "name", "avatar"}, ...]} */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "supporters", columnDefinition = "jsonb")
    private JSONObject supporters;

    @Column(name = "event_id", nullable = false)
    private Integer eventId;
}
