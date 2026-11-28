package com.example.final_project.repository;

import com.alibaba.fastjson2.JSONObject;
import com.example.final_project.entity.AgendaEntity;
import com.example.final_project.entity.EventEntity;
import com.example.final_project.model.dto.response.AgendaResponse;
import com.example.final_project.model.dto.response.landingPage.AllFieldInLandingPage;
import com.example.final_project.model.dto.response.landingPage.EventDetailInLandingPage;
import com.example.final_project.model.dto.response.landingPage.EventResponseLandingPage;
import com.example.final_project.model.dto.response.landingPage.FormResponse;
import com.example.final_project.model.dto.response.landingPage.PopularEventResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Read-only queries for the public landing page; only published (is_post) events are exposed. */
public interface LandingPageRepository extends JpaRepository<EventEntity, Integer> {

    /** Popular-event row; attendee is COUNT(*), a bigint. */
    interface PopularEventRow {
        Integer getEventId();
        String getEventName();
        String getPoster();
        String getDescription();
        Long getAttendee();
    }

    // ---------------------------------------------------------------- queries

    @Query("select e from EventEntity e where e.eventId = :eventId and e.isPost = true")
    Optional<EventEntity> findPublishedEvent(@Param("eventId") Integer eventId);

    @Query("select a from AgendaEntity a where a.eventId = :eventId")
    List<AgendaEntity> findAgendasByEventId(@Param("eventId") Integer eventId);

    @Query("select e.registrationForm from EventEntity e where e.eventId = :eventId")
    JSONObject findRegistrationForm(@Param("eventId") Integer eventId);

    /*
     * Landing-page search. Optional filters use "has…" flags with non-null placeholder values.
     * dateMode: 0 = none, 1 = start date only, 2 = end date only, 3 = both.
     * A "same day" match is written as a [day, next day) range.
     */
    @Query("""
            select new com.example.final_project.model.dto.response.landingPage.AllFieldInLandingPage(
                c.categoryName, e.eventId, e.eventName, e.description, e.startDate,
                e.address, e.poster, e.isOpen, o.orgName, o.logo)
            from EventEntity e, CategoryEntity c, OrganizationEntity o
            where c.categoryId = e.categoryId and o.orgId = e.orgId and e.isPost = true
              and (:hasName = false or (lower(e.eventName) like lower(concat(:name, '%'))
                                        or lower(e.eventName) like lower(concat('% ', :name))
                                        or lower(e.eventName) like lower(concat('% ', :name, ' %'))))
              and (:hasCategory = false or c.categoryName = :categoryName)
              and (:hasStatus = false or e.isOpen = :status)
              and (:dateMode = 0
                   or (:dateMode = 3 and ((:startDate >= e.startDate and :endDate <= e.endDate)
                                          or (:startDate <= e.startDate and :endDate >= e.endDate)))
                   or (:dateMode = 1 and e.startDate >= :startDay and e.startDate < :startNextDay)
                   or (:dateMode = 2 and e.endDate >= :endDay and e.endDate < :endNextDay))
            """)
    List<AllFieldInLandingPage> search(@Param("hasName") boolean hasName, @Param("name") String name,
                                       @Param("hasCategory") boolean hasCategory, @Param("categoryName") String categoryName,
                                       @Param("hasStatus") boolean hasStatus, @Param("status") Boolean status,
                                       @Param("dateMode") int dateMode,
                                       @Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate,
                                       @Param("startDay") LocalDateTime startDay, @Param("startNextDay") LocalDateTime startNextDay,
                                       @Param("endDay") LocalDateTime endDay, @Param("endNextDay") LocalDateTime endNextDay);

    @Query(value = """
            SELECT e.event_id AS "eventId", e.event_name AS "eventName", e.poster AS "poster",
                   e.description AS "description", COUNT(a.attendee_id) AS "attendee"
            FROM event e INNER JOIN attendee a ON e.event_id = a.event_id
            WHERE e.is_post = true AND e.is_open = true
            GROUP BY e.event_id
            HAVING COUNT(a.attendee_id) >= :attendees AND COUNT(a.attendee_id) != 0
            ORDER BY "attendee" DESC LIMIT 8
            """, nativeQuery = true)
    List<PopularEventRow> findPopularEvents(@Param("attendees") Double attendees);

    @Query(value = """
            SELECT COUNT(a.attendee_id) AS attendee
            FROM event e INNER JOIN attendee a ON e.event_id = a.event_id
            WHERE e.is_post = true AND e.is_open = true
            GROUP BY e.event_id
            ORDER BY attendee DESC LIMIT 1
            """, nativeQuery = true)
    Long findMaximumAttendeeInEvents();

    @Query(value = """
            SELECT distinct on (c.cate_name) c.cate_name FROM category c
                INNER JOIN event e ON c.cate_id = e.cate_id
            WHERE c.cate_id = e.cate_id AND e.is_post = true
            """, nativeQuery = true)
    List<String> getAllCategoryNames();

    @Query("""
            select new com.example.final_project.model.dto.response.landingPage.EventResponseLandingPage(
                e.eventId, e.eventName, e.description, e.startDate, e.address, e.poster, e.isOpen, o.orgName, o.logo)
            from EventEntity e, CategoryEntity c, OrganizationEntity o
            where c.categoryId = e.categoryId and o.orgId = e.orgId
              and e.isPost = true and c.categoryName = :cateName
            order by e.startDate
            """)
    List<EventResponseLandingPage> findPublishedByCategoryName(@Param("cateName") String cateName, Pageable page);

    @Query("select e.eventId from EventEntity e where e.eventId = :eventId and e.isPost = true")
    Integer getEventById(@Param("eventId") Integer eventId);

    @Query("select count(a) from AttendeeEntity a where a.eventId = :eventId")
    long countAttendees(@Param("eventId") Integer eventId);

    // ------------------------------------------- API used by the services (unchanged)

    default EventDetailInLandingPage getDetailEventByEventId(Integer eventId) {
        return findPublishedEvent(eventId).map(e -> {
            AgendaResponse agenda = findAgendasByEventId(eventId).stream().findFirst()
                    .map(a -> new AgendaResponse(a.getAgendaId(), a.getData(), a.getEventId()))
                    .orElse(null);
            return new EventDetailInLandingPage(e.getEventId(), e.getEventName(), e.getDescription(),
                    e.getAddress(), e.getStartDate(), e.getPoster(), e.getIsOpen(), agenda);
        }).orElse(null);
    }

    /** Null when the event does not exist or has no form (like the old single-column select). */
    default FormResponse getFormByEventId(Integer eventId) {
        JSONObject form = findRegistrationForm(eventId);
        return form == null ? null : new FormResponse(form);
    }

    default List<AllFieldInLandingPage> searchEvent(String eventName, String categoryName, Boolean status,
                                                    LocalDateTime startDateTime, LocalDateTime endDateTime) {
        // no filter at all returns nothing (the old provider generated "WHERE 1=0")
        if (eventName == null && categoryName == null && status == null && startDateTime == null && endDateTime == null)
            return List.of();
        LocalDateTime start = startDateTime == null ? EventRepository.NO_DATE : startDateTime;
        LocalDateTime end = endDateTime == null ? EventRepository.NO_DATE : endDateTime;
        int dateMode = startDateTime != null && endDateTime != null ? 3
                : startDateTime != null ? 1 : endDateTime != null ? 2 : 0;
        return search(eventName != null && !eventName.isEmpty(), eventName == null ? "" : eventName,
                categoryName != null, categoryName == null ? "" : categoryName,
                status != null, status != null && status,
                dateMode, start, end,
                start.toLocalDate().atStartOfDay(), start.toLocalDate().plusDays(1).atStartOfDay(),
                end.toLocalDate().atStartOfDay(), end.toLocalDate().plusDays(1).atStartOfDay());
    }

    default List<PopularEventResponse> getAllPopularEvent(Double attendees) {
        return findPopularEvents(attendees).stream()
                .map(r -> new PopularEventResponse(r.getEventId(), r.getEventName(), r.getPoster(), r.getDescription(),
                        r.getAttendee() == null ? null : r.getAttendee().intValue()))
                .toList();
    }

    /** Null when no published, open event has attendees. */
    default Integer getMaximumAttendeeInEvents() {
        Long max = findMaximumAttendeeInEvents();
        return max == null ? null : max.intValue();
    }

    default List<EventResponseLandingPage> getEventByCategoryName(String cateName, Integer offset, Integer limit) {
        // LIMIT 0 returned nothing; services always pass offset = (page - 1) * limit
        if (limit == null || limit <= 0) return List.of();
        if (offset < 0 || offset % limit != 0)
            throw new IllegalArgumentException("offset must be a non-negative multiple of limit");
        return findPublishedByCategoryName(cateName, PageRequest.of(offset / limit, limit));
    }

    default Integer getTotalAttendees(Integer eventId) {
        return (int) countAttendees(eventId);
    }
}
