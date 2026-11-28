package com.example.eventmaster.repository;

import com.example.eventmaster.entity.MemberHistoryEntity;
import com.example.eventmaster.security.Member;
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
