package com.globaports.backend.exception;

import java.time.LocalDateTime;
import java.util.Map;

/** Formato único de error para todo el API. El frontend solo necesita leer "message" y "campos". */
public record ApiError(int status, String error, String message, Map<String, String> campos, LocalDateTime timestamp) {

    public static ApiError of(int status, String error, String message) {
        return new ApiError(status, error, message, null, LocalDateTime.now());
    }

    public static ApiError of(int status, String error, String message, Map<String, String> campos) {
        return new ApiError(status, error, message, campos, LocalDateTime.now());
    }
}
