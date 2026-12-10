package com.example.eventmaster.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

import java.text.MessageFormat;

/**
 * Every error this API returns: a stable code, its HTTP status and the message the client sees.
 *
 * <p>Services never write messages; they throw a code:
 *
 * <pre>{@code
 * throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
 * throw new ApiException(ErrorCode.EVENT_NOT_FOUND, eventId);   // -> "Event id : 42 not found"
 * }</pre>
 *
 * <p>A message may carry {@link MessageFormat} placeholders ({@code {0}}). Arguments end up in the
 * response body, so pass ids and names only, never a password, token or OTP code. In a message
 * that takes arguments a literal single quote must be doubled ({@code don''t}).
 *
 * <p>The frontend shows {@code detail} (the message) in its toasts and, in one place, compares it
 * to {@link #ASSET_NAME_DUPLICATE}'s text: change wording with that in mind.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // ----- request / generic -----
    VALIDATION_FAILED("V001", HttpStatus.BAD_REQUEST, "Request validation failed"),
    INTERNAL_ERROR("S001", HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred"),

    // ----- authentication / registration -----
    EMAIL_ALREADY_EXISTS("A001", HttpStatus.BAD_REQUEST, "This email is already register"),
    EMAIL_NOT_FOUND("A002", HttpStatus.NOT_FOUND, "Email does not exist"),
    PASSWORD_MISMATCH("A003", HttpStatus.BAD_REQUEST, "Password and Confirm password do not matched"),
    OLD_PASSWORD_MISMATCH("A004", HttpStatus.BAD_REQUEST, "Old password does not match"),
    ORGANIZATION_CODE_NOT_FOUND("A005", HttpStatus.NOT_FOUND, "Organization code is not found"),
    WRONG_EMAIL("A006", HttpStatus.BAD_REQUEST, "Wrong Email. Attempts left: {0}"),
    WRONG_PASSWORD("A007", HttpStatus.BAD_REQUEST, "Wrong Password. Attempts left: {0}"),
    ACCOUNT_LOCKED("A008", HttpStatus.LOCKED, "Too many failed login attempts. Try again in {0} minute(s)."),
    ROLE_INVALID("A009", HttpStatus.NOT_FOUND, "Role is invalid"),
    ADMIN_NOT_VERIFIED("A010", HttpStatus.BAD_REQUEST, "This account is not verified otp code"),
    ACCOUNT_NOT_VERIFIED("A011", HttpStatus.BAD_REQUEST, "This account is not verified yet"),
    ACCOUNT_NOT_APPROVED("A012", HttpStatus.BAD_REQUEST, "This account is not approved yet"),
    REFRESH_TOKEN_INVALID("A013", HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired"),

    // ----- OTP -----
    OTP_NOT_FOUND("O001", HttpStatus.NOT_FOUND, "OTP code is not found"),
    OTP_WRONG("O002", HttpStatus.NOT_FOUND, "Wrong OTP code"),
    OTP_EMAIL_MISMATCH("O003", HttpStatus.BAD_REQUEST, "This OTP code is not match with your email"),
    OTP_NOT_VERIFIED("O004", HttpStatus.BAD_REQUEST, "OTP code is not verified"),
    OTP_EXPIRED("O005", HttpStatus.BAD_REQUEST, "OTP code is expired"),
    OTP_SEND_FAILED("O006", HttpStatus.INTERNAL_SERVER_ERROR, "Unable to send OTP code."),

    // ----- members / organizations -----
    MEMBER_NOT_FOUND("M001", HttpStatus.NOT_FOUND, "Member not found"),
    MEMBER_ID_NOT_FOUND("M002", HttpStatus.NOT_FOUND, "Member id : {0} not found"),
    ADMIN_CANNOT_BE_DELETED("M003", HttpStatus.BAD_REQUEST, "You can't delete whose role as admin"),
    MEMBER_HAS_CATEGORIES("M004", HttpStatus.BAD_REQUEST, "Cannot delete this member because this member has create category"),
    ORGANIZATION_NOT_FOUND("M005", HttpStatus.NOT_FOUND, "Organization not found"),

    // ----- events / agenda / landing page -----
    EVENT_NOT_FOUND("E001", HttpStatus.NOT_FOUND, "Event id : {0} not found"),
    EVENT_START_IN_PAST("E002", HttpStatus.BAD_REQUEST, "Start date must be later than now"),
    EVENT_START_AFTER_END("E003", HttpStatus.BAD_REQUEST, "Start date must be earlier than end date"),
    EVENT_NOT_PUBLISHED("E004", HttpStatus.BAD_REQUEST, "Event id : {0} is not published"),
    EVENT_FORM_NOT_FOUND("E005", HttpStatus.NOT_FOUND, "Event id : {0} don''t have form"),
    EVENT_FULL("E006", HttpStatus.BAD_REQUEST, "Attendee in event is full"),
    AGENDA_ALREADY_EXISTS("E007", HttpStatus.BAD_REQUEST, "An event has only one agenda"),

    // ----- categories -----
    CATEGORY_NOT_FOUND("C001", HttpStatus.NOT_FOUND, "Cannot find this category"),
    CATEGORY_ID_NOT_FOUND("C002", HttpStatus.NOT_FOUND, "Category id : {0} not found"),
    CATEGORY_NAME_NOT_FOUND("C003", HttpStatus.NOT_FOUND, "Category name : {0} not found"),
    CATEGORY_NAME_DUPLICATE("C004", HttpStatus.BAD_REQUEST, "Duplicate category name"),
    CATEGORY_IN_USE("C005", HttpStatus.BAD_REQUEST, "Cannot delete this category because it is using in event table"),

    // ----- assets -----
    ASSET_NOT_FOUND("AS001", HttpStatus.NOT_FOUND, "Asset id : {0} not found"),
    ASSET_QTY_INVALID("AS002", HttpStatus.BAD_REQUEST, "Qty must be greater than 0"),
    ASSET_NAME_DUPLICATE("AS003", HttpStatus.BAD_REQUEST, "Duplicate asset name"),

    // ----- attendees -----
    ATTENDEE_NOT_FOUND("AT001", HttpStatus.NOT_FOUND, "Attendee is not found in database"),
    ATTENDEE_ID_NOT_FOUND("AT002", HttpStatus.NOT_FOUND, "Attendee id : {0} not found in database"),

    // ----- materials -----
    MATERIAL_NOT_FOUND("MT001", HttpStatus.NOT_FOUND, "Material id : {0} not found"),
    MATERIALS_NOT_FOUND("MT002", HttpStatus.NOT_FOUND, "Material id is not found"),
    EVENT_HAS_NO_MATERIAL("MT003", HttpStatus.NOT_FOUND, "This event id : {0} has no any material"),
    MATERIAL_EMPTY("MT004", HttpStatus.BAD_REQUEST, "Material cannot be empty"),
    MATERIAL_STATUS_NOT_HANDLER("MT005", HttpStatus.BAD_REQUEST, "You don't have permission to change status except you are a handler"),
    MATERIAL_STATUS_FORBIDDEN("MT006", HttpStatus.BAD_REQUEST, "You don't have permission to change status even if You are a handler"),

    // ----- files / field formats -----
    FILE_FORMAT_NOT_SUPPORTED("F001", HttpStatus.BAD_REQUEST, "File format not supported"),
    IMAGE_FORMAT_INVALID("F002", HttpStatus.BAD_REQUEST, "Invalid image format"),
    PHONE_MUST_START_WITH_ZERO("F003", HttpStatus.BAD_REQUEST, "Phone number must start with number 0"),
    PHONE_LENGTH_INVALID("F004", HttpStatus.BAD_REQUEST, "length of phone number must be more than 8 and less than 12"),
    PHONE_MUST_BE_NUMBER("F005", HttpStatus.BAD_REQUEST, "Phone number must be number");

    private final String code;
    private final HttpStatus status;

    /** The raw message, {@link MessageFormat} placeholders included. */
    private final String message;

    /**
     * Renders the message with the given arguments. With none, the message is returned untouched:
     * {@link MessageFormat} would otherwise eat the single quote in "don't".
     */
    public String formatMessage(Object... args) {
        if (args == null || args.length == 0) {
            return message;
        }
        // as text, so an id of 9999 does not come out as "9,999"
        Object[] asText = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            asText[i] = String.valueOf(args[i]);
        }
        return MessageFormat.format(message, asText);
    }

    /** Shorthand for {@code new ApiException(this, args)}. */
    public ApiException exception(Object... args) {
        return new ApiException(this, args);
    }
}
