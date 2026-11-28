package com.example.eventmaster.repository;

import com.example.eventmaster.mapper.AgendaMapper;

import com.example.eventmaster.entity.AgendaEntity;
import com.example.eventmaster.dto.response.Agenda;
import com.example.eventmaster.dto.response.AgendaResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** An event has at most one agenda (enforced in AgendaServiceImpl). */
public interface AgendaRepository extends JpaRepository<AgendaEntity, Integer> {

    // ---------------------------------------------------------------- queries

    Optional<AgendaEntity> findByEventId(Integer eventId);

    @Query("select a.agendaId from AgendaEntity a where a.eventId = :eventId")
    Integer findAgendaIdByEventId(@Param("eventId") Integer eventId);

    @Query("select a.eventId from AgendaEntity a where a.eventId = :eventId")
    Integer findEventIdByEventIdInAgendaTable(@Param("eventId") Integer eventId);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from AgendaEntity a where a.eventId = :eventId")
    void deleteAgendaByEventId(@Param("eventId") Integer eventId);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AgendaEntity a set a.data = null where a.eventId = :eventId")
    void clearDataInAgenda(@Param("eventId") Integer eventId);

    // ------------------------------------------- API used by the services (unchanged)

    default Agenda createAgenda(Agenda agendaData, Integer eventId) {
        AgendaEntity saved = save(AgendaEntity.builder()
                .data(agendaData == null ? null : agendaData.getData())
                .eventId(eventId)
                .build());
        return new Agenda(saved.getData());
    }

    default AgendaResponse getAgendaByEventId(Integer eventId) {
        return findByEventId(eventId).map(AgendaMapper::toResponse).orElse(null);
    }

    @Transactional
    default AgendaResponse updateAgendaByEventId(Integer eventId, Agenda agendaData) {
        return findByEventId(eventId).map(entity -> {
            entity.setData(agendaData == null ? null : agendaData.getData());
            return AgendaMapper.toResponse(saveAndFlush(entity));
        }).orElse(null);
    }

}
