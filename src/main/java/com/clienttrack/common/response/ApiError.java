package com.clienttrack.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/** Error envelope: {code, message, fieldErrors?}. */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(String code, String message, Map<String, String> fieldErrors) {

    public static ApiError of(String code, String message) {
        return new ApiError(code, message, null);
    }
}
