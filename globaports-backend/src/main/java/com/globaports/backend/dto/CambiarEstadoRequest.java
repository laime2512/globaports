package com.globaports.backend.dto;

import com.globaports.backend.domain.EstadoPedido;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CambiarEstadoRequest(
        @NotNull EstadoPedido nuevoEstado,
        @Size(max = 1000) String observaciones) {
}
