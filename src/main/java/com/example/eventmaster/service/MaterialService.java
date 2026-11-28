package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.MaterialStatusCount;
import com.example.eventmaster.entity.enums.Status;
import com.example.eventmaster.dto.request.material.MaterialRequestForCreating;
import com.example.eventmaster.dto.request.material.MaterialRequestForMultiCreate;
import com.example.eventmaster.dto.request.material.MaterialRequestForUpdating;
import com.example.eventmaster.dto.request.material.MultipleDelete;
import com.example.eventmaster.dto.response.Material;
import com.example.eventmaster.dto.response.material.MaterialResponse;

import java.util.List;

public interface MaterialService {
    List<Material> getAllMaterials(Integer eventId);

    MaterialStatusCount countMaterialByStatus(Integer eventId);

    void deleteMaterialById(Integer materialId);

    void deleteMaterialByIds(MultipleDelete materialIds);

    Material getMaterialById(Integer materialId);

    List<Material> SearchMaterialByName(String materialName, Integer eventId);

    MaterialResponse createMaterial(MaterialRequestForCreating materialRequest);

    void createMultipleMaterials(List<MaterialRequestForMultiCreate> materialRequestForMultiCreateList);

    MaterialResponse updateMaterialDataByMaterialId(Integer materialId, MaterialRequestForUpdating materialRequestForUpdating);

    void updateMaterialStatus(Integer materialId, Status statusId);
}