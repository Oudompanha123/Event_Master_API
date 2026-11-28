package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.profile.MemberProfileResponse;
import com.example.eventmaster.repository.projection.ProfileView;

/** Profile projection to API response. */
public final class ProfileMapper {

    private ProfileMapper() {
    }

    public static MemberProfileResponse toProfile(ProfileView v) {
        if (v == null) return null;
        return new MemberProfileResponse(v.getMemberId(), v.getMemberName(), v.getGender(), v.getEmail(),
                v.getAddress(), v.getPicture(), v.getPhone(), v.getDateOfBirth());
    }
}
