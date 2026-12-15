package com.globaports.backend.dto;

import com.globaports.backend.domain.EtapaAccion;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EtapaRequest(@NotNull EtapaAccion accion,
                           Long operarioId,
                           @Min(0) Integer cantidadMerma,
                           @Size(max = 1000) String observaciones) {
}
