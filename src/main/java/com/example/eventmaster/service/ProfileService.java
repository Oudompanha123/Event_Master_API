package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.Organization;
import com.example.eventmaster.dto.request.profile.ChangePasswordRequest;
import com.example.eventmaster.dto.request.profile.MemberRequest;
import com.example.eventmaster.dto.request.profile.OrganizationRequest;
import com.example.eventmaster.dto.response.profile.MemberProfileResponse;

public interface ProfileService {
    MemberProfileResponse findProfileMember();

    MemberProfileResponse updateProfile(Integer profileId, MemberRequest memberRequest);

    Organization findProfileOrganization();

    Organization updateProfileOrganization(Integer orgId, OrganizationRequest organizationRequest);

    String changePassword(ChangePasswordRequest changePasswordRequest);

}
