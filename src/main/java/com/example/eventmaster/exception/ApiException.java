package com.example.eventmaster.exception;

import lombok.Getter;

/**
 * The one exception services throw. The status and message come from the {@link ErrorCode}, so a
 * service never writes either:
 *
 * <pre>{@code throw new ApiException(ErrorCode.EVENT_NOT_FOUND, eventId);}</pre>
 *
 * {@link GlobalException} turns it into a ProblemDetail with the code's status, its message as
 * {@code detail} and the code itself as {@code code}.
 */
@Getter
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;

    /** @param args values for the message's placeholders: ids and names only. */
    public ApiException(ErrorCode errorCode, Object... args) {
        super(errorCode.formatMessage(args));
        this.errorCode = errorCode;
    }
}
