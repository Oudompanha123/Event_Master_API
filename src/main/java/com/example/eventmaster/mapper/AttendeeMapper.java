package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.Attendee;
import com.example.eventmaster.entity.AttendeeEntity;

/** Attendee entity to API model. */
public final class AttendeeMapper {

    private AttendeeMapper() {
    }

    public static Attendee toAttendee(AttendeeEntity entity) {
        return new Attendee(entity.getAttendeeId(), entity.getData());
    }
}
