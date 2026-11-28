package com.example.eventmaster.security;

import com.example.eventmaster.security.Member;
import org.springframework.security.core.context.SecurityContextHolder;

public class Token {
    public static Integer getOrgIdByToken(){
        Member userDetails = (Member) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userDetails.getOrganization().getOrgId();
    }
    public static Integer getMemberIdByToken(){
        Member userDetails = (Member) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userDetails.getMemberId();
    }
    public static String getEmailByToken(){
        Member userDetails = (Member) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userDetails.getEmail();
    }
}
