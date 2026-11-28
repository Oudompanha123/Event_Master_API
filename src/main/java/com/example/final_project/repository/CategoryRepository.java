package com.example.final_project.repository;

import com.example.final_project.entity.CategoryEntity;
import com.example.final_project.model.Category;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Integer> {

    /** Category row with the creator's name (list view). */
    interface CategoryWithCreatorView {
        Integer getCategoryId();
        String getCategoryName();
        Object getCreatedAt(); // Timestamp or LocalDateTime, depending on the JDBC/Hibernate mapping
        String getCreatedBy();
    }

    // ---- queries ----

    // inner join: categories whose creator no longer exists in member are left out, as before
    @Query(nativeQuery = true, value = """
        SELECT cate_id AS "categoryId", cate_name AS "categoryName", created_at AS "createdAt",
               member.member_name AS "createdBy"
        FROM category INNER JOIN member ON category.created_by = member.member_id
        WHERE category.org_id = :orgId ORDER BY update_at DESC LIMIT :limit OFFSET :offset
        """)
    List<CategoryWithCreatorView> findPageWithCreator(@Param("orgId") Integer orgId,
                                                      @Param("offset") Integer offset,
                                                      @Param("limit") Integer limit);

    @Query(nativeQuery = true, value = """
        SELECT COUNT(*)::int FROM category INNER JOIN member ON category.created_by = member.member_id
        WHERE category.org_id = :orgId
        """)
    Integer getAllCategoryRecords(@Param("orgId") Integer orgId);

    // insert/update go through SQL so created_at/update_at keep using the database clock and defaults
    @Transactional
    @Query(nativeQuery = true, value = """
        INSERT INTO category (cate_name, org_id, created_by)
        VALUES (:categoryName, :orgId, :memberId) RETURNING *
        """)
    CategoryEntity insertRow(@Param("categoryName") String categoryName, @Param("orgId") Integer orgId,
                             @Param("memberId") Integer memberId);

    @Query(nativeQuery = true, value = "SELECT cate_name FROM category WHERE org_id = :orgId")
    List<String> getAllCategoryName(@Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = """
        SELECT COUNT(*)::int FROM event WHERE org_id = :orgId AND cate_id = :categoryId
        """)
    Integer countCategoryUseInEvent(@Param("orgId") Integer orgId, @Param("categoryId") Integer categoryId);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = "DELETE FROM category WHERE cate_id = :categoryId")
    void deleteCategory(@Param("categoryId") Integer categoryId);

    Optional<CategoryEntity> findByCategoryIdAndOrgId(Integer categoryId, Integer orgId);

    @Transactional
    @Query(nativeQuery = true, value = """
        UPDATE category SET cate_name = :categoryName, update_at = current_timestamp
        WHERE cate_id = :categoryId RETURNING *
        """)
    CategoryEntity updateRow(@Param("categoryId") Integer categoryId, @Param("categoryName") String categoryName);

    Optional<CategoryEntity> findFirstByCategoryNameAndOrgId(String categoryName, Integer orgId);

    // ---- methods the services call, returning the API model ----

    default List<Category> getAllCategories(Integer orgId, Integer offset, Integer limit) {
        return findPageWithCreator(orgId, offset, limit).stream()
                .map(v -> new Category(v.getCategoryId(), v.getCategoryName(), toDate(v.getCreatedAt()), v.getCreatedBy()))
                .toList();
    }

    default Category createCategory(String categoryName, Integer orgIdByToken, Integer memberIdByToken) {
        return toModel(insertRow(categoryName, orgIdByToken, memberIdByToken));
    }

    default Category getCategoryById(Integer cateId, Integer orgId) {
        return findByCategoryIdAndOrgId(cateId, orgId).map(CategoryRepository::toModel).orElse(null);
    }

    default Category updateCategoryById(Integer categoryId, String categoryName) {
        return toModel(updateRow(categoryId, categoryName));
    }

    default Category getCategoryByName(String cateName, Integer orgId) {
        return findFirstByCategoryNameAndOrgId(cateName, orgId).map(CategoryRepository::toModel).orElse(null);
    }

    /**
     * Entity → API model. Outside the list view the old mapper put the raw created_by
     * column (the creator's member id) into createBy, so that is kept here.
     */
    private static Category toModel(CategoryEntity e) {
        if (e == null) return null;
        return new Category(
                e.getCategoryId(),
                e.getCategoryName(),
                toDate(e.getCreatedAt()),
                e.getCreatedBy() == null ? null : String.valueOf(e.getCreatedBy()));
    }

    private static Date toDate(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp ts) return new Date(ts.getTime());
        if (value instanceof LocalDateTime ldt) return new Date(Timestamp.valueOf(ldt).getTime());
        if (value instanceof Date d) return d;
        throw new IllegalStateException("Unexpected created_at type: " + value.getClass());
    }
}
