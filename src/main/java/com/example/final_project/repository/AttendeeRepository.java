package com.example.final_project.repository;

import com.example.final_project.entity.AttendeeEntity;
import com.example.final_project.model.Attendee;
import com.example.final_project.model.dto.request.AttendeeRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AttendeeRepository extends JpaRepository<AttendeeEntity, Integer> {

    // ---------------------------------------------------------------- queries

    long countByEventId(Integer eventId);

    /** No ORDER BY, exactly like the original query. */
    @Query(value = "SELECT * FROM attendee WHERE event_id = :eventId LIMIT :limit OFFSET :offset", nativeQuery = true)
    List<AttendeeEntity> findPageByEventId(@Param("eventId") Integer eventId,
                                           @Param("offset") Integer offset,
                                           @Param("limit") Integer limit);

    /** Name (start of any word) or phone (prefix) match inside the jsonb form answers. */
    String SEARCH_WHERE = """
            WHERE (data->>'name' ILIKE CONCAT(:term, '%')
                   OR data->>'name' ILIKE CONCAT('% ', :term)
                   OR data->>'name' ILIKE CONCAT('% ', :term, ' %')
                   OR data->>'phone' ILIKE CONCAT(:term, '%'))
              AND event_id = :eventId
            """;

    @Query(value = "SELECT COUNT(*) FROM attendee " + SEARCH_WHERE, nativeQuery = true)
    long countSearch(@Param("eventId") Integer eventId, @Param("term") String attendeeNameOrPhone);

    @Query(value = "SELECT * FROM attendee " + SEARCH_WHERE + " LIMIT :limit OFFSET :offset", nativeQuery = true)
    List<AttendeeEntity> search(@Param("eventId") Integer eventId, @Param("term") String attendeeNameOrPhone,
                                @Param("offset") Integer offset, @Param("limit") Integer limit);

    // ------------------------------------------- API used by the services (unchanged)

    default Attendee createAttendee(AttendeeRequest attendeeRequest) {
        AttendeeEntity saved = save(AttendeeEntity.builder()
                .data(attendeeRequest.getData())
                .eventId(attendeeRequest.getEventId())
                // the old INSERT left status to the column default (false)
                .status(false)
                .build());
        return toAttendee(saved);
    }

    default Integer getTotalAttendeeRecord(Integer eventId) {
        return (int) countByEventId(eventId);
    }

    default List<Attendee> getAttendeesByEventId(Integer eventId, Integer offset, Integer limit) {
        return findPageByEventId(eventId, offset, limit).stream().map(AttendeeRepository::toAttendee).toList();
    }

    default void deleteAttendeeById(Integer attendeeId) {
        deleteById(attendeeId);
    }

    default Attendee getAttendeeByAttendeeId(Integer attendeeId) {
        return findById(attendeeId).map(AttendeeRepository::toAttendee).orElse(null);
    }

    default Integer getTotalAttendeeRecordsFromSearch(Integer eventId, String attendeeNameOrPhone) {
        return (int) countSearch(eventId, attendeeNameOrPhone);
    }

    default List<Attendee> searchAttendeeByNameOrPhone(Integer eventId, String attendeeNameOrPhone,
                                                       Integer offset, Integer limit) {
        return search(eventId, attendeeNameOrPhone, offset, limit).stream().map(AttendeeRepository::toAttendee).toList();
    }

    private static Attendee toAttendee(AttendeeEntity entity) {
        return new Attendee(entity.getAttendeeId(), entity.getData());
    }
}
