package com.example.final_project.repository;

import com.example.final_project.entity.MemberHistoryEntity;
import com.example.final_project.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberHistoryRepository extends JpaRepository<MemberHistoryEntity, Integer> {

    /** Keeps a copy of a member who is about to be deleted. */
    default void insertToHistory(Member member) {
        save(MemberHistoryEntity.builder()
                .memberId(member.getMemberId())
                .memberName(member.getMemberName())
                .orgId(member.getOrganization() == null ? null : member.getOrganization().getOrgId())
                .role(member.getRole())
                .picture(member.getPicture())
                .email(member.getEmail())
                .phone(member.getPhone())
                .build());
    }
}
