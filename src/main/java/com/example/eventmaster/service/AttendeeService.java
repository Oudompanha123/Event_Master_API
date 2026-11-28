package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.Attendee;
import com.example.eventmaster.dto.request.AttendeeRequest;

import java.util.List;

public interface AttendeeService {
    Attendee createAttendee(AttendeeRequest attendeeRequest);

    Integer getTotalAttendeeRecord(Integer eventId);

    List<Attendee> getAttendeesByEventId(Integer eventId, Integer offset, Integer limit);

    void deleteAttendeeById(Integer attendeeId);

    Integer getTotalAttendeeRecordsFromSearch(Integer eventId, String attendeeNameOrPhone);

    List<Attendee> searchAttendeeByNameOrPhone(Integer eventId, String attendeeNameOrPhone, Integer offset, Integer limit);
}
