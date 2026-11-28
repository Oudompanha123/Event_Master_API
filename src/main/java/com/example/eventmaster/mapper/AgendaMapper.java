package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.AgendaResponse;
import com.example.eventmaster.entity.AgendaEntity;

/** Agenda entity to API response. */
public final class AgendaMapper {

    private AgendaMapper() {
    }

    public static AgendaResponse toResponse(AgendaEntity entity) {
        return new AgendaResponse(entity.getAgendaId(), entity.getData(), entity.getEventId());
    }
}
