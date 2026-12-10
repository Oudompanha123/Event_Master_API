package com.example.eventmaster.service.impl;

import com.example.eventmaster.exception.ApiException;
import com.example.eventmaster.exception.ErrorCode;
import com.example.eventmaster.dto.response.Agenda;
import com.example.eventmaster.dto.response.AgendaResponse;
import com.example.eventmaster.dto.response.Event;
import com.example.eventmaster.repository.AgendaRepository;
import com.example.eventmaster.repository.EventRepository;
import com.example.eventmaster.service.AgendaService;
import com.example.eventmaster.security.Token;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AllArgsConstructor
public class AgendaServiceImpl implements AgendaService {
    private final AgendaRepository agendaRepository;
    private final EventRepository eventRepository;
    @Override
    public Agenda createAgenda(Agenda agenda, Integer eventId) {
        // Check event id in database or not
        Event event = eventRepository.getEventById(Token.getOrgIdByToken(), eventId);
        if(event == null)
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, eventId);

        // check 1 event has only one agenda
        Integer agendaId = agendaRepository.findAgendaIdByEventId(eventId);
        if(agendaId != null)
            throw new ApiException(ErrorCode.AGENDA_ALREADY_EXISTS);

        return agendaRepository.createAgenda(agenda, eventId);
    }

    @Override
    public AgendaResponse getAgendaByEventId(Integer eventId) {
        Integer agendaId = agendaRepository.findAgendaIdByEventId(eventId);
        if(agendaId == null)
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, eventId);
        return agendaRepository.getAgendaByEventId(eventId);
    }

    @Override
    public void deleteAgendaByEventId(Integer eventId) {
        // check event id exists or not
        if(agendaRepository.findEventIdByEventIdInAgendaTable(eventId) == null)
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, eventId);

        agendaRepository.deleteAgendaByEventId(eventId);
    }

    // clear + set must happen together
    @Override
    @Transactional
    public AgendaResponse updateAgendaByEventId(Agenda agenda, Integer eventId) {
        // check event id exists or not
        if(agendaRepository.findEventIdByEventIdInAgendaTable(eventId) == null)
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, eventId);

        // clear data in agenda
        agendaRepository.clearDataInAgenda(eventId);

        return agendaRepository.updateAgendaByEventId(eventId, agenda);
    }
}
