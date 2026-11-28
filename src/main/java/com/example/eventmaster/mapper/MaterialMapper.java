package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.Material;
import com.example.eventmaster.dto.response.MaterialStatusCount;
import com.example.eventmaster.repository.projection.MaterialHandlerRow;
import com.example.eventmaster.repository.projection.MaterialStatusCountRow;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Material query rows to API models, and request values to entity values. */
public final class MaterialMapper {

    private MaterialMapper() {
    }

    public static Material toMaterial(MaterialHandlerRow r) {
        return new Material(
                r.materialId(),
                r.materialName(),
                r.qty() == null ? 0f : r.qty().floatValue(),
                r.unit(),
                r.assignDate() == null ? null : r.assignDate().toLocalDate(),
                r.dueDate() == null ? null : r.dueDate().toLocalDate(),
                r.handlerId(),
                r.handlerName(),
                r.picture(),
                r.supporters(),
                r.status(),
                r.remark());
    }

    /** Float.toString keeps the value the user typed (1.1f -> 1.1, not 1.10000002384...). */
    public static BigDecimal toBigDecimal(float value) {
        return new BigDecimal(Float.toString(value));
    }

    public static LocalDateTime atStartOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    public static MaterialStatusCount toStatusCount(MaterialStatusCountRow c) {
        return new MaterialStatusCount(c.total().intValue(), c.pending().intValue(), c.onGoing().intValue(),
                c.done().intValue(), c.issue().intValue());
    }
}
