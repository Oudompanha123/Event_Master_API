package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.landingPage.*;

import java.time.LocalDateTime;
import java.util.List;

public interface LandingPageService {

    EventDetailInLandingPage getDetailEventByEventId(Integer eventId);

    FormResponse getFormByEventId(Integer eventId);

    List<EventsByCategory> searchEvent(String eventName, String categoryName, Boolean status, LocalDateTime startDateTime, LocalDateTime endDateTime);

    List<PopularEventResponse> getAllPopularEvent();

    List<EventResponseLandingPage> getEventByCategoryName(String cateName, Integer offset, Integer limit);

    List<String> getAllCategoryNames();
}
