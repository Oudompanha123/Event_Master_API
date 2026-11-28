package com.example.eventmaster.repository;

import com.example.eventmaster.mapper.CategoryMapper;
import com.example.eventmaster.repository.projection.CategoryRow;

import com.example.eventmaster.repository.projection.CategoryWithCreatorView;

import com.example.eventmaster.entity.CategoryEntity;
import com.example.eventmaster.dto.response.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Integer> {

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
        VALUES (:categoryName, :orgId, :memberId)
        RETURNING cate_id AS "categoryId", cate_name AS "categoryName", created_at AS "createdAt", created_by AS "createdBy"
        """)
    CategoryRow insertRow(@Param("categoryName") String categoryName, @Param("orgId") Integer orgId,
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
        WHERE cate_id = :categoryId
        RETURNING cate_id AS "categoryId", cate_name AS "categoryName", created_at AS "createdAt", created_by AS "createdBy"
        """)
    CategoryRow updateRow(@Param("categoryId") Integer categoryId, @Param("categoryName") String categoryName);

    Optional<CategoryEntity> findFirstByCategoryNameAndOrgId(String categoryName, Integer orgId);

    // ---- methods the services call, returning the API model ----

    default List<Category> getAllCategories(Integer orgId, Integer offset, Integer limit) {
        return findPageWithCreator(orgId, offset, limit).stream()
                .map(CategoryMapper::toCategory)
                .toList();
    }

    default Category createCategory(String categoryName, Integer orgIdByToken, Integer memberIdByToken) {
        return CategoryMapper.toModel(insertRow(categoryName, orgIdByToken, memberIdByToken));
    }

    default Category getCategoryById(Integer cateId, Integer orgId) {
        return findByCategoryIdAndOrgId(cateId, orgId).map(CategoryMapper::toModel).orElse(null);
    }

    default Category updateCategoryById(Integer categoryId, String categoryName) {
        return CategoryMapper.toModel(updateRow(categoryId, categoryName));
    }

    default Category getCategoryByName(String cateName, Integer orgId) {
        return findFirstByCategoryNameAndOrgId(cateName, orgId).map(CategoryMapper::toModel).orElse(null);
    }

}
