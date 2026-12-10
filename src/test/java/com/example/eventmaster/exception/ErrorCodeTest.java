package com.example.eventmaster.exception;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorCodeTest {

    @Test
    void codesAreUnique() {
        Set<String> seen = new HashSet<>();
        Arrays.stream(ErrorCode.values())
                .forEach(e -> assertThat(seen.add(e.getCode())).as("duplicate code %s", e.getCode()).isTrue());
    }

    @Test
    void templatedMessageRendersIdsAsText() {
        assertThat(new ApiException(ErrorCode.EVENT_NOT_FOUND, 12345).getMessage())
                .isEqualTo("Event id : 12345 not found");
    }

    @Test
    void quotesSurviveWithAndWithoutArguments() {
        assertThat(new ApiException(ErrorCode.EVENT_FORM_NOT_FOUND, 7).getMessage())
                .isEqualTo("Event id : 7 don't have form");
        assertThat(ErrorCode.ADMIN_CANNOT_BE_DELETED.formatMessage())
                .isEqualTo("You can't delete whose role as admin");
    }

    @Test
    void exceptionCarriesItsCode() {
        ApiException ex = ErrorCode.EMAIL_ALREADY_EXISTS.exception();
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS);
        assertThat(ex.getMessage()).isEqualTo("This email is already register");
    }

    @Test
    void frontendMatchesThisTextExactly() {
        // CreateNewAssetComponent compares detail to this string
        assertThat(ErrorCode.ASSET_NAME_DUPLICATE.getMessage()).isEqualTo("Duplicate asset name");
    }
}
