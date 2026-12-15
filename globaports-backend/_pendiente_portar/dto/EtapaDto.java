package com.globaports.backend.dto;

import com.globaports.backend.entity.OrdenProduccionEtapa;

import java.time.LocalDateTime;

public record EtapaDto(Long id, String pedidoId, Long detallePedidoId, String etapa, Long operarioId, String operario,
                       String estadoEtapa, LocalDateTime fechaInicio, LocalDateTime fechaFin, Integer cantidadMerma,
                       String observacionesPlanta) {
    public static EtapaDto de(OrdenProduccionEtapa e) {
        return new EtapaDto(e.getId(), e.getPedidoId(), e.getDetallePedidoId(), e.getEtapa(),
                e.getOperario() != null ? e.getOperario().getId() : null,
                e.getOperario() != null ? e.getOperario().getNombreCompleto() : null,
                e.getEstadoEtapa(), e.getFechaInicio(), e.getFechaFin(), e.getCantidadMerma(), e.getObservacionesPlanta());
    }
}
