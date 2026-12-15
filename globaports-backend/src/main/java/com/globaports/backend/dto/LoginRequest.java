package com.globaports.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 60) String username,
        @NotBlank @Size(max = 72) String password) {
}
