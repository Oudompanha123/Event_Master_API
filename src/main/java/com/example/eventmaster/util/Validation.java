package com.example.eventmaster.util;

import com.example.eventmaster.exception.ApiException;
import com.example.eventmaster.exception.ErrorCode;

public class Validation {
    public static void validatePhoneNumber(String phoneNumber){
        if(!phoneNumber.startsWith("0"))
            throw new ApiException(ErrorCode.PHONE_MUST_START_WITH_ZERO);
        else if (phoneNumber.length() < 9)
            throw new ApiException(ErrorCode.PHONE_LENGTH_INVALID);
        if(phoneNumber.length() > 11)
            throw new ApiException(ErrorCode.PHONE_LENGTH_INVALID);
        for (char digit : phoneNumber.toCharArray())
            if (!Character.isDigit(digit))
                throw new ApiException(ErrorCode.PHONE_MUST_BE_NUMBER);
    }

    public static void validateImage(String image){
        String[] validFormats = {
                ".png", ".jpg", ".jpeg", ".gif", ".bmp", ".tiff", ".tif",
                ".webp", ".svg", ".ico", ".pdf", ".eps"
        };
        boolean isValid = false;
        for(String validFormat : validFormats){
            if (image.endsWith(validFormat)) {
                isValid = true;
                break;
            }
        }
        if(!isValid)
            throw new ApiException(ErrorCode.IMAGE_FORMAT_INVALID);
    }
}
