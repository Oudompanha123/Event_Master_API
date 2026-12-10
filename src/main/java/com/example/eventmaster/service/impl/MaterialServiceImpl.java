package com.example.eventmaster.service.impl;

import com.example.eventmaster.exception.ApiException;
import com.example.eventmaster.exception.ErrorCode;
import com.example.eventmaster.dto.response.MaterialStatusCount;
import com.example.eventmaster.security.Member;
import com.example.eventmaster.entity.enums.Roles;
import com.example.eventmaster.entity.enums.Status;
import com.example.eventmaster.dto.request.material.MaterialRequestForCreating;
import com.example.eventmaster.dto.request.material.MaterialRequestForMultiCreate;
import com.example.eventmaster.dto.request.material.MaterialRequestForUpdating;
import com.example.eventmaster.dto.request.material.MultipleDelete;
import com.example.eventmaster.dto.response.Material;
import com.example.eventmaster.dto.response.material.MaterialResponse;
import com.example.eventmaster.repository.EventRepository;
import com.example.eventmaster.repository.MaterialRepository;
import com.example.eventmaster.repository.MemberRepository;
import com.example.eventmaster.service.MaterialService;
import com.example.eventmaster.security.Token;
import lombok.AllArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Objects;

@Service
@AllArgsConstructor
public class MaterialServiceImpl implements MaterialService {
    private final MaterialRepository materialRepository;
    private final EventRepository eventRepository;
    private final MemberRepository memberRepository;
    private final ModelMapper modelMapper;

    @Override
    public List<Material> getAllMaterials(Integer eventId) {
        if(eventRepository.getEventById(Token.getOrgIdByToken(), eventId) == null)
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, eventId);

        List<Integer> eventIdList = materialRepository.getAllEventIdInMaterialTable();
        if(eventIdList.contains(eventId))
            return materialRepository.getAllMaterial(eventId);
        else
            throw new ApiException(ErrorCode.EVENT_HAS_NO_MATERIAL, eventId);
    }

    @Override
    public MaterialStatusCount countMaterialByStatus(Integer eventId) {
        return materialRepository.getMaterialStatusCount(eventId);
    }

    @Override
    public void deleteMaterialById(Integer materialId) {
        if(materialRepository.getMaterialById(materialId) == null)
            throw new ApiException(ErrorCode.MATERIAL_NOT_FOUND, materialId);
        materialRepository.deleteMaterialById(materialId);
    }

    @Override
    public void deleteMaterialByIds(MultipleDelete materialIds) {
        // check empty data in list
        if(materialIds.getMaterialIds().isEmpty())
            throw new ApiException(ErrorCode.MATERIAL_EMPTY);

        // all id that pass from client must be match all, else throw exception
        if(materialRepository.getMaterialByIds(materialIds) != materialIds.getMaterialIds().size())
            throw new ApiException(ErrorCode.MATERIALS_NOT_FOUND);
        materialRepository.deleteMaterialByIds(materialIds);
    }

    @Override
    public Material getMaterialById(Integer materialId) {
        if(materialRepository.getMaterialById(materialId) == null)
            throw new ApiException(ErrorCode.MATERIAL_NOT_FOUND, materialId);
        return materialRepository.getMaterialById(materialId);
    }

    @Override
    public List<Material> SearchMaterialByName(String materialName, Integer eventId) {
        if(eventRepository.getEventById(Token.getOrgIdByToken(), eventId) == null)
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, eventId);
        return materialRepository.searchMaterialByName(materialName, eventId);
    }

    @Override
    public MaterialResponse createMaterial(MaterialRequestForCreating materialRequest) {

        if(materialRequest.getHandlerId() == null)
            materialRequest.setHandlerId(null);
        else if(memberRepository.getMemberByMemberId(materialRequest.getHandlerId(), Token.getOrgIdByToken()) == null)
            throw new ApiException(ErrorCode.MEMBER_ID_NOT_FOUND, materialRequest.getHandlerId());

        // check event id exists or not
        if(eventRepository.getEventById(Token.getOrgIdByToken(), materialRequest.getEventId()) == null)
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, materialRequest.getEventId());

        // create material
        return modelMapper.map(materialRepository.createMaterial(materialRequest), MaterialResponse.class);
    }

    // All rows are saved together: if one row fails, none of them are saved.
    @Override
    @Transactional
    public void createMultipleMaterials(List<MaterialRequestForMultiCreate> materialRequestForMultiCreateList) {
        MaterialRequestForCreating materialRequestForCreating;
        for(MaterialRequestForMultiCreate materialRequestForMultiCreate : materialRequestForMultiCreateList){
            materialRequestForCreating = modelMapper.map(materialRequestForMultiCreate, MaterialRequestForCreating.class);
            // ModelMapper does not copy the JSON supporters object reliably, so copy it directly
            materialRequestForCreating.setSupporters(materialRequestForMultiCreate.getSupporters());
            createMaterial(materialRequestForCreating);
        }
    }

    @Override
    public MaterialResponse updateMaterialDataByMaterialId(Integer materialId, MaterialRequestForUpdating materialRequestForUpdating) {

        // check event id exist or not
        if(eventRepository.getEventById(Token.getOrgIdByToken(), materialRequestForUpdating.getEventId()) == null)
            throw new ApiException(ErrorCode.EVENT_NOT_FOUND, materialRequestForUpdating.getEventId());

        if(materialRepository.getMaterialIdByMaterialId(materialId, materialRequestForUpdating.getEventId()) == null)
            throw new ApiException(ErrorCode.MATERIAL_NOT_FOUND, materialId);

        if(materialRequestForUpdating.getHandlerId() == null)
            materialRequestForUpdating.setHandlerId(null);

        // check permission, if role user and is not a handler, don't have permission to change status
        Integer memberId = Token.getMemberIdByToken();
        Member member = memberRepository.getMemberByMemberId(memberId, Token.getOrgIdByToken());
        if(member.getRole().equals(Roles.ROLE_USER)){
            Material materialResponse = materialRepository.getMaterialById(materialId);
            if(!Objects.equals(memberId, materialResponse.getHandlerId()))
                throw new ApiException(ErrorCode.MATERIAL_STATUS_NOT_HANDLER);
        }

        // if handlerId is thrown, check it exists or not
        if(materialRequestForUpdating.getHandlerId() != null){
            // check handler id exists or not
            if(memberRepository.getMemberByMemberId(materialRequestForUpdating.getHandlerId(), Token.getOrgIdByToken()) == null)
                throw new ApiException(ErrorCode.MEMBER_ID_NOT_FOUND, materialRequestForUpdating.getHandlerId());
        }

        return materialRepository.updateMaterialDataByMaterialId(materialId, materialRequestForUpdating);
    }

    @Override
    public void updateMaterialStatus(Integer materialId, Status status) {

        // check permission, if role user and is not a handler, don't have permission to change status
        Integer memberId = Token.getMemberIdByToken();
        Member member = memberRepository.getMemberByMemberId(memberId, Token.getOrgIdByToken());
        if(member.getRole().equals(Roles.ROLE_USER)){
            Material materialResponse = materialRepository.getMaterialById(materialId);
            if(!Objects.equals(memberId, materialResponse.getHandlerId()))
                throw new ApiException(ErrorCode.MATERIAL_STATUS_FORBIDDEN);
        }

        if(materialRepository.getMaterialById(materialId) == null)
            throw new ApiException(ErrorCode.MATERIAL_NOT_FOUND, materialId);
        materialRepository.updateMaterialStatus(materialId, status);
    }
}