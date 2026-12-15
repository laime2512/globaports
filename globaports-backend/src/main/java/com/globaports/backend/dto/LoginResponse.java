package com.globaports.backend.dto;

public record LoginResponse(String token, String tipoToken, long expiraEnMs, SesionDTO sesion) {
}
