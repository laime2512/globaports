package com.globaports.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnularPagoRequest(@NotBlank(message = "El motivo es obligatorio") @Size(max = 500) String motivo) {
}
