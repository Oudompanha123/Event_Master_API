package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.Agenda;
import com.example.eventmaster.dto.response.AgendaResponse;

public interface AgendaService {
    Agenda createAgenda(Agenda agenda, Integer eventId);

    AgendaResponse getAgendaByEventId(Integer eventId);

    void deleteAgendaByEventId(Integer eventId);

    AgendaResponse updateAgendaByEventId(Agenda agenda, Integer eventId);
}
