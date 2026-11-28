package com.example.final_project.repository;

import com.alibaba.fastjson2.JSONObject;
import com.example.final_project.entity.CategoryEntity;
import com.example.final_project.entity.EventEntity;
import com.example.final_project.model.Category;
import com.example.final_project.model.Event;
import com.example.final_project.model.dto.request.event.EventRequest;
import com.example.final_project.model.dto.request.event.FormRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public interface EventRepository extends JpaRepository<EventEntity, Integer> {

    /** Placeholder bound for absent optional filters, so PostgreSQL never sees an untyped null. */
    LocalDateTime NO_DATE = LocalDateTime.of(1970, 1, 1, 0, 0);

    // ---------------------------------------------------------------- queries

    long countByOrgId(Integer orgId);

    Optional<EventEntity> findByEventIdAndOrgId(Integer eventId, Integer orgId);

    @Query(value = """
            SELECT * FROM event WHERE org_id = :orgId
            ORDER BY created_at DESC LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<EventEntity> findPageByOrgId(@Param("orgId") Integer orgId,
                                      @Param("offset") Integer offset,
                                      @Param("limit") Integer limit);

    /** Categories referenced by a batch of events (Event.category is filled from these). */
    @Query("select c from CategoryEntity c where c.categoryId in :ids")
    List<CategoryEntity> findCategoriesByIds(@Param("ids") Collection<Integer> ids);

    /*
     * Event search for the dashboard. Every optional filter has a "has…" flag so its value can
     * be bound as a non-null placeholder. dateMode: 0 = no date filter, 1 = start date only,
     * 2 = end date only, 3 = both (date range), matching the old SqlScriptFilterEvent rules.
     */
    String SEARCH_WHERE = """
            WHERE org_id = :orgId
              AND (:hasName = false OR (event_name ILIKE CONCAT(:name, '%')
                                        OR event_name ILIKE CONCAT('% ', :name)
                                        OR event_name ILIKE CONCAT('% ', :name, ' %')))
              AND (:hasCategory = false OR cate_id = :categoryId)
              AND (:hasStatus = false OR is_open = :status)
              AND (:dateMode = 0
                   OR (:dateMode = 3 AND ((CAST(:startDate AS timestamp) >= start_date AND CAST(:endDate AS timestamp) <= end_date)
                                          OR (CAST(:startDate AS timestamp) <= start_date AND CAST(:endDate AS timestamp) >= end_date)))
                   OR (:dateMode = 1 AND DATE(CAST(:startDate AS timestamp)) = DATE(start_date))
                   OR (:dateMode = 2 AND DATE(CAST(:endDate AS timestamp)) = DATE(end_date)))
            """;

    @Query(value = "SELECT COUNT(*) FROM event " + SEARCH_WHERE, nativeQuery = true)
    long countSearch(@Param("orgId") Integer orgId,
                     @Param("hasName") boolean hasName, @Param("name") String name,
                     @Param("hasCategory") boolean hasCategory, @Param("categoryId") Integer categoryId,
                     @Param("hasStatus") boolean hasStatus, @Param("status") Boolean status,
                     @Param("dateMode") int dateMode,
                     @Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);

    @Query(value = "SELECT * FROM event " + SEARCH_WHERE + " LIMIT :limit OFFSET :offset", nativeQuery = true)
    List<EventEntity> search(@Param("orgId") Integer orgId,
                             @Param("hasName") boolean hasName, @Param("name") String name,
                             @Param("hasCategory") boolean hasCategory, @Param("categoryId") Integer categoryId,
                             @Param("hasStatus") boolean hasStatus, @Param("status") Boolean status,
                             @Param("dateMode") int dateMode,
                             @Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate,
                             @Param("offset") Integer offset, @Param("limit") Integer limit);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from EventEntity e where e.eventId = :eventId and e.orgId = :orgId")
    void deleteByEventIdAndOrgId(@Param("eventId") Integer eventId, @Param("orgId") Integer orgId);

    /** created_at is (oddly) reset to now on every update; kept from the original SQL. */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE event SET event_name = :eventName, start_date = :startDate, end_date = :endDate,
                duration = :duration, address = :address, poster = :poster, description = :description,
                is_post = :isPost, max_attendee = :maxAttendee, cate_id = :categoryId, created_at = current_timestamp
            WHERE event_id = :eventId AND org_id = :orgId
            """, nativeQuery = true)
    int updateFields(@Param("eventId") Integer eventId, @Param("orgId") Integer orgId,
                     @Param("eventName") String eventName,
                     @Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate,
                     @Param("duration") String duration, @Param("address") String address,
                     @Param("poster") String poster, @Param("description") String description,
                     @Param("isPost") Boolean isPost, @Param("maxAttendee") Integer maxAttendee,
                     @Param("categoryId") Integer categoryId);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE event SET is_open = :isOpen, created_at = current_timestamp
            WHERE event_id = :eventId AND org_id = :orgId
            """, nativeQuery = true)
    void setOpenById(@Param("eventId") Integer eventId, @Param("orgId") Integer orgId,
                     @Param("isOpen") boolean isOpen);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE event SET registration_form = null WHERE event_id = :eventId AND org_id = :orgId",
            nativeQuery = true)
    void clearRegistrationFormById(@Param("eventId") Integer eventId, @Param("orgId") Integer orgId);

    /** Called by the scheduler in FinalProjectApplication. */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE event SET is_open = FALSE
            WHERE is_open = TRUE AND end_date <= CURRENT_TIMESTAMP
            """, nativeQuery = true)
    void autoCloseEvent();

    // ------------------------------------------- API used by the services (unchanged)

    default Integer getTotalEventRecords(Integer orgId) {
        return (int) countByOrgId(orgId);
    }

    default List<Event> getAllEvents(Integer orgId, Integer offset, Integer limit) {
        return toEvents(findPageByOrgId(orgId, offset, limit));
    }

    default Event getEventById(Integer orgId, Integer eventId) {
        return findByEventIdAndOrgId(eventId, orgId).map(this::toEvent).orElse(null);
    }

    default Event getEventByIdNoOrgId(Integer eventId) {
        return findById(eventId).map(this::toEvent).orElse(null);
    }

    @Transactional
    default Event createEvent(Integer orgId, EventRequest eventRequest) {
        EventEntity saved = save(EventEntity.builder()
                .eventName(eventRequest.getEventName())
                .startDate(eventRequest.getStartDate())
                .endDate(eventRequest.getEndDate())
                .duration(eventRequest.getDuration())
                .address(eventRequest.getAddress())
                .poster(eventRequest.getPoster())
                .description(eventRequest.getDescription())
                .isPost(eventRequest.getIsPost())
                // the old INSERT left is_open to the column default (true)
                .isOpen(true)
                .maxAttendee(eventRequest.getMaxAttendee())
                .registrationForm(eventRequest.getDataJsonString() == null
                        ? null : JSONObject.parseObject(eventRequest.getDataJsonString()))
                .categoryId(eventRequest.getCategoryId())
                .orgId(orgId)
                .build());
        return toEvent(saved);
    }

    default void deleteEventById(Integer orgId, Integer eventId) {
        deleteByEventIdAndOrgId(eventId, orgId);
    }

    @Transactional
    default Event updateEventById(EventRequest event, Integer eventId, Integer orgId) {
        int updated = updateFields(eventId, orgId, event.getEventName(), event.getStartDate(), event.getEndDate(),
                event.getDuration(), event.getAddress(), event.getPoster(), event.getDescription(),
                event.getIsPost(), event.getMaxAttendee(), event.getCategoryId());
        return updated == 0 ? null : getEventById(orgId, eventId);
    }

    default void updateActiveById(Integer eventId, Integer orgId, boolean isOpen) {
        setOpenById(eventId, orgId, isOpen);
    }

    default Integer getTotalEventRecordsFromSearch(String eventName, Integer categoryId, Boolean status,
                                                   LocalDateTime startDateTime, LocalDateTime endDateTime,
                                                   Integer orgId) {
        return (int) countSearch(orgId,
                hasText(eventName), nonNull(eventName),
                categoryId != null, categoryId == null ? 0 : categoryId,
                status != null, status != null && status,
                dateMode(startDateTime, endDateTime),
                startDateTime == null ? NO_DATE : startDateTime, endDateTime == null ? NO_DATE : endDateTime);
    }

    default List<Event> getSearchAllEvent(String eventName, Integer categoryId, Boolean status,
                                          LocalDateTime startDateTime, LocalDateTime endDateTime,
                                          Integer orgId, Integer offset, Integer limit) {
        return toEvents(search(orgId,
                hasText(eventName), nonNull(eventName),
                categoryId != null, categoryId == null ? 0 : categoryId,
                status != null, status != null && status,
                dateMode(startDateTime, endDateTime),
                startDateTime == null ? NO_DATE : startDateTime, endDateTime == null ? NO_DATE : endDateTime,
                offset, limit));
    }

    @Transactional
    default Event modifyRegistrationForm(Integer eventId, FormRequest formRequest, Integer orgId) {
        return findByEventIdAndOrgId(eventId, orgId).map(entity -> {
            entity.setRegistrationForm(formRequest == null ? null : formRequest.getData());
            return toEvent(saveAndFlush(entity));
        }).orElse(null);
    }

    // ---------------------------------------------------------------- mapping

    private static boolean hasText(String s) {
        return s != null && !s.isEmpty();
    }

    private static String nonNull(String s) {
        return s == null ? "" : s;
    }

    private static int dateMode(LocalDateTime start, LocalDateTime end) {
        if (start != null && end != null) return 3;
        if (start != null) return 1;
        if (end != null) return 2;
        return 0;
    }

    default Event toEvent(EventEntity entity) {
        return toEvents(List.of(entity)).get(0);
    }

    /** Maps events and fills Event.category with one query for the whole batch. */
    default List<Event> toEvents(List<EventEntity> entities) {
        if (entities.isEmpty()) return List.of();
        List<Integer> categoryIds = entities.stream().map(EventEntity::getCategoryId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Integer, CategoryEntity> categories = findCategoriesByIds(categoryIds).stream()
                .collect(Collectors.toMap(CategoryEntity::getCategoryId, Function.identity()));
        return entities.stream().map(e -> {
            CategoryEntity c = categories.get(e.getCategoryId());
            // the old nested select matched the category on (cate_id, event.org_id)
            Category category = (c == null || !Objects.equals(c.getOrgId(), e.getOrgId())) ? null
                    : new Category(c.getCategoryId(), c.getCategoryName(),
                    c.getCreatedAt() == null ? null : Timestamp.valueOf(c.getCreatedAt()),
                    // SELECT * returned created_by (the member id), mapped into the String field
                    c.getCreatedBy() == null ? null : String.valueOf(c.getCreatedBy()));
            Event event = new Event();
            event.setEventId(e.getEventId());
            event.setEventName(e.getEventName());
            event.setDescription(e.getDescription());
            event.setStartDate(e.getStartDate());
            event.setEndDate(e.getEndDate());
            event.setDuration(e.getDuration());
            event.setAddress(e.getAddress());
            event.setPoster(e.getPoster());
            event.setIsOpen(e.getIsOpen());
            event.setIsPost(e.getIsPost());
            event.setMaxAttendee(e.getMaxAttendee());
            event.setCategory(category);
            event.setForm(e.getRegistrationForm());
            return event;
        }).toList();
    }
}
