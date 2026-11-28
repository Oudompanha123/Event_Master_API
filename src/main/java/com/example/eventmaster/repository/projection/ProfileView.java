package com.example.eventmaster.repository.projection;

public interface ProfileView {
    Integer getMemberId();
    String getMemberName();
    String getGender();
    String getEmail();
    String getAddress();
    String getPicture();
    String getPhone();
    String getDateOfBirth(); // the API returns the date as text (yyyy-MM-dd), as MyBatis did
}
