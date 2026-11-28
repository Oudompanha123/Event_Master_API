package com.example.final_project.repository;

import com.example.final_project.entity.MaterialEntity;
import com.example.final_project.model.Material;
import com.example.final_project.model.MaterialStatusCount;
import com.example.final_project.model.constant.Status;
import com.example.final_project.model.dto.request.material.MaterialRequestForCreating;
import com.example.final_project.model.dto.request.material.MaterialRequestForUpdating;
import com.example.final_project.model.dto.request.material.MultipleDelete;
import com.example.final_project.model.dto.response.material.MaterialResponse;
import com.example.final_project.repository.projection.MaterialHandlerRow;
import com.example.final_project.repository.projection.MaterialStatusCountRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MaterialRepository extends JpaRepository<MaterialEntity, Integer> {

    /**
     * Select list shared by the material queries. The handler resolves through member, falling
     * back to member_history for deleted members (same as the old coalesce SQL).
     */
    String MATERIAL_ROW = """
            select new com.example.final_project.repository.projection.MaterialHandlerRow(
                m.materialId, m.materialName, m.qty, m.unit, m.assignDate, m.dueDate,
                coalesce(mb.memberName, mh.memberName),
                coalesce(mb.memberId, mh.memberId),
                coalesce(mb.picture, mh.picture),
                m.supporters, m.status, m.remark)
            from MaterialEntity m
                left join MemberEntity mb on mb.memberId = m.handlerId
                left join MemberHistoryEntity mh on mh.memberId = m.handlerId
            """;

    // ---- queries ----

    @Query(MATERIAL_ROW + " where m.eventId = :eventId order by m.dueDate")
    List<MaterialHandlerRow> findMaterialRowsByEventId(@Param("eventId") Integer eventId);

    @Query(MATERIAL_ROW + " where m.materialId = :materialId")
    Optional<MaterialHandlerRow> findMaterialRowById(@Param("materialId") Integer materialId);

    // matches a word start: "chair" finds "Chair", "Big chair" and "Big chair set"
    @Query(MATERIAL_ROW + """
             where m.eventId = :eventId
               and (m.materialName ilike concat(:name, '%')
                    or m.materialName ilike concat('% ', :name)
                    or m.materialName ilike concat('% ', :name, ' %'))
            """)
    List<MaterialHandlerRow> searchMaterialRowsByName(@Param("name") String materialName,
                                                      @Param("eventId") Integer eventId);

    @Query("""
            select new com.example.final_project.repository.projection.MaterialStatusCountRow(
                count(m),
                count(case when m.status = :pending then 1 end),
                count(case when m.status = :onGoing then 1 end),
                count(case when m.status = :done then 1 end),
                count(case when m.status = :issue then 1 end))
            from MaterialEntity m
            where m.eventId = :eventId
            """)
    MaterialStatusCountRow countStatusesByEventId(@Param("eventId") Integer eventId,
                                                 @Param("pending") Status pending,
                                                 @Param("onGoing") Status onGoing,
                                                 @Param("done") Status done,
                                                 @Param("issue") Status issue);

    @Query("select m.materialId from MaterialEntity m where m.materialId = :materialId and m.eventId = :eventId")
    Integer findMaterialIdByIdAndEventId(@Param("materialId") Integer materialId, @Param("eventId") Integer eventId);

    @Query("select m.eventId from MaterialEntity m")
    List<Integer> findAllEventIds();

    @Query("select count(m) from MaterialEntity m where m.materialId in :ids")
    long countByIds(@Param("ids") List<Integer> ids);

    @Modifying
    @Transactional
    @Query("update MaterialEntity m set m.status = :status where m.materialId = :materialId")
    void setStatus(@Param("materialId") Integer materialId, @Param("status") Status status);

    // ---- methods the services call (signatures kept from the MyBatis mapper) ----

    default List<Material> getAllMaterial(Integer eventId) {
        return findMaterialRowsByEventId(eventId).stream().map(MaterialRepository::toMaterial).toList();
    }

    default MaterialStatusCount getMaterialStatusCount(Integer eventId) {
        MaterialStatusCountRow c = countStatusesByEventId(eventId, Status.Pending, Status.OnGoing, Status.Done, Status.Issue);
        return new MaterialStatusCount(c.total().intValue(), c.pending().intValue(), c.onGoing().intValue(),
                c.done().intValue(), c.issue().intValue());
    }

    default void deleteMaterialById(Integer materialId) {
        deleteById(materialId);
    }

    default void deleteMaterialByIds(MultipleDelete materialIds) {
        deleteAllByIdInBatch(materialIds.getMaterialIds());
    }

    /** Number of the given ids that exist. */
    default Integer getMaterialByIds(MultipleDelete materialIds) {
        return (int) countByIds(materialIds.getMaterialIds());
    }

    default Material getMaterialById(Integer materialId) {
        return findMaterialRowById(materialId).map(MaterialRepository::toMaterial).orElse(null);
    }

    default Integer getMaterialIdByMaterialId(Integer materialId, Integer eventId) {
        return findMaterialIdByIdAndEventId(materialId, eventId);
    }

    default List<Integer> getAllEventIdInMaterialTable() {
        return findAllEventIds();
    }

    default List<Material> searchMaterialByName(String materialName, Integer eventId) {
        return searchMaterialRowsByName(materialName, eventId).stream().map(MaterialRepository::toMaterial).toList();
    }

    /**
     * Inserts the material (to_get starts equal to qty, remark "No Remark") and returns it as
     * stored, including the assign_date the database filled in.
     */
    default Material createMaterial(MaterialRequestForCreating request) {
        BigDecimal qty = toBigDecimal(request.getQty());
        MaterialEntity saved = save(MaterialEntity.builder()
                .materialName(request.getMaterialName())
                .qty(qty)
                .toGet(qty)
                .unit(request.getUnit())
                .remark("No Remark")
                .status(request.getStatus())
                .dueDate(atStartOfDay(request.getDueDate()))
                .handlerId(request.getHandlerId())
                .supporters(request.getSupporters())
                .eventId(request.getEventId())
                .build());
        flush();
        // re-read through a query: assign_date is set by the database, not the entity
        return getMaterialById(saved.getMaterialId());
    }

    /**
     * Updates name, qty, unit, status, due date, handler and supporters.
     * Returns null, as the MyBatis version did (its UPDATE had no RETURNING).
     */
    default MaterialResponse updateMaterialDataByMaterialId(Integer materialId, MaterialRequestForUpdating request) {
        findById(materialId).ifPresent(material -> {
            material.setMaterialName(request.getMaterialName());
            material.setQty(toBigDecimal(request.getQty()));
            material.setUnit(request.getUnit());
            material.setStatus(request.getStatus());
            material.setDueDate(atStartOfDay(request.getDueDate()));
            material.setHandlerId(request.getHandlerId());
            material.setSupporters(request.getSupporters());
            save(material);
        });
        return null;
    }

    default void updateMaterialStatus(Integer materialId, Status status) {
        setStatus(materialId, status);
    }

    // ---- mapping ----

    private static Material toMaterial(MaterialHandlerRow r) {
        return new Material(
                r.materialId(),
                r.materialName(),
                r.qty() == null ? 0f : r.qty().floatValue(),
                r.unit(),
                r.assignDate() == null ? null : r.assignDate().toLocalDate(),
                r.dueDate() == null ? null : r.dueDate().toLocalDate(),
                r.handlerId(),
                r.handlerName(),
                r.picture(),
                r.supporters(),
                r.status(),
                r.remark());
    }

    /** Float.toString keeps the value the user typed (1.1f -> 1.1, not 1.10000002384...). */
    private static BigDecimal toBigDecimal(float value) {
        return new BigDecimal(Float.toString(value));
    }

    private static LocalDateTime atStartOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }
}
