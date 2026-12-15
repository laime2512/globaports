package com.globaports.backend.dto;

import com.globaports.backend.entity.Bitacora;

import java.time.LocalDateTime;

public record BitacoraDto(String codigoBitacora, LocalDateTime fechaHora, String pedidoId, String estadoAnterior,
                          String estadoNuevo, String usuario, String rolEjecutor, String observaciones) {
    public static BitacoraDto de(Bitacora b) {
        return new BitacoraDto(b.getCodigoBitacora(), b.getFechaHora(), b.getPedidoId(), b.getEstadoAnterior(),
                b.getEstadoNuevo(), b.getUsuario().getNombreCompleto(), b.getRolEjecutor(), b.getObservaciones());
    }
}
