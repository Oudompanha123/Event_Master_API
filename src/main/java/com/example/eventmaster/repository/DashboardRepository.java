package com.example.eventmaster.repository;

import com.example.eventmaster.entity.EventEntity;
import com.example.eventmaster.dto.response.CategoryEventCount;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Read-only counts for the overview page; spans several tables, so it only uses native queries. */
public interface DashboardRepository extends Repository<EventEntity, Integer> {

    interface CategoryEventCountView {
        String getCateName();
        Integer getCount();
    }

    @Query(nativeQuery = true, value = "SELECT COUNT(*)::int FROM event WHERE org_id = :orgId")
    Integer getEventCount(@Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = "SELECT COUNT(*)::int FROM event WHERE org_id = :orgId AND is_post = true")
    Integer getPublishEventCount(@Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = """
        SELECT COUNT(*)::int FROM attendee INNER JOIN event ON event.event_id = attendee.event_id
        WHERE event.org_id = :orgId
        """)
    Integer getAttendeeCount(@Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = "SELECT COUNT(*)::int FROM member WHERE org_id = :orgId AND is_approve = true")
    Integer getMemberCount(@Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = """
        SELECT cate_name AS "cateName", COUNT(*)::int AS count
        FROM category INNER JOIN event ON category.cate_id = event.cate_id
        WHERE category.org_id = :orgId AND event.org_id = :orgId GROUP BY category.cate_id
        """)
    List<CategoryEventCountView> findCategoryEventCounts(@Param("orgId") Integer orgId);

    default List<CategoryEventCount> getCategoryEventCountList(Integer orgId) {
        return findCategoryEventCounts(orgId).stream()
                .map(v -> new CategoryEventCount(v.getCateName(), v.getCount()))
                .toList();
    }
}
