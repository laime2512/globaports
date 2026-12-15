package com.globaports.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Activar / desactivar clientes y productos (baja lógica, nunca DELETE). */
public record CambiarEstadoRegistroRequest(@NotBlank @Pattern(regexp = "ACTIVO|INACTIVO") String estado) {
}
