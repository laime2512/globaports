package com.globaports.backend.dto;

public record ColaProduccionDto(PedidoResumenDto pedido, int etapasTotal, int etapasCompletadas, String etapaActual) {
}
