package com.example.final_project.repository;

import com.example.final_project.entity.AgendaEntity;
import com.example.final_project.model.Agenda;
import com.example.final_project.model.dto.response.AgendaResponse;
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
        return findByEventId(eventId).map(AgendaRepository::toResponse).orElse(null);
    }

    @Transactional
    default AgendaResponse updateAgendaByEventId(Integer eventId, Agenda agendaData) {
        return findByEventId(eventId).map(entity -> {
            entity.setData(agendaData == null ? null : agendaData.getData());
            return toResponse(saveAndFlush(entity));
        }).orElse(null);
    }

    private static AgendaResponse toResponse(AgendaEntity entity) {
        return new AgendaResponse(entity.getAgendaId(), entity.getData(), entity.getEventId());
    }
}
