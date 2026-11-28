package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.Category;
import com.example.eventmaster.entity.CategoryEntity;
import com.example.eventmaster.repository.projection.CategoryRow;
import com.example.eventmaster.repository.projection.CategoryWithCreatorView;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Date;

/** Category entity and list-view projection to API model. */
public final class CategoryMapper {

    private CategoryMapper() {
    }

    /**
     * Entity → API model. Outside the list view the old mapper put the raw created_by
     * column (the creator's member id) into createBy, so that is kept here.
     */
    public static Category toModel(CategoryEntity e) {
        if (e == null) return null;
        return new Category(
                e.getCategoryId(),
                e.getCategoryName(),
                toDate(e.getCreatedAt()),
                e.getCreatedBy() == null ? null : String.valueOf(e.getCreatedBy()));
    }

    public static Date toDate(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp ts) return new Date(ts.getTime());
        if (value instanceof LocalDateTime ldt) return new Date(Timestamp.valueOf(ldt).getTime());
        if (value instanceof Date d) return d;
        throw new IllegalStateException("Unexpected created_at type: " + value.getClass());
    }

    /** List view: createBy holds the creator's name. */
    public static Category toCategory(CategoryWithCreatorView v) {
        return new Category(v.getCategoryId(), v.getCategoryName(), toDate(v.getCreatedAt()), v.getCreatedBy());
    }

    /** Same mapping as {@link #toModel(CategoryEntity)}, for an INSERT/UPDATE ... RETURNING row. */
    public static Category toModel(CategoryRow r) {
        if (r == null) return null;
        return new Category(
                r.getCategoryId(),
                r.getCategoryName(),
                toDate(r.getCreatedAt()),
                r.getCreatedBy() == null ? null : String.valueOf(r.getCreatedBy()));
    }
}
