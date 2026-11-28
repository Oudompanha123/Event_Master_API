package com.example.final_project.repository.projection;

import com.alibaba.fastjson2.JSONObject;
import com.example.final_project.model.constant.Status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A material row joined with its handler. The handler's name, id and picture
 * come from member, or from member_history when the member was deleted.
 * Filled by the HQL constructor expressions in MaterialRepository.
 */
public record MaterialHandlerRow(
        Integer materialId,
        String materialName,
        BigDecimal qty,
        String unit,
        LocalDateTime assignDate,
        LocalDateTime dueDate,
        String handlerName,
        Integer handlerId,
        String picture,
        JSONObject supporters,
        Status status,
        String remark
) {
}
