package com.globaports.backend.dto;

import com.globaports.backend.domain.EstadoPedido;

import java.time.LocalDateTime;

public record BitacoraDTO(String codigoBitacora, LocalDateTime fechaHora, EstadoPedido estadoAnterior,
                          EstadoPedido estadoNuevo, String usuario, String rolEjecutor, String observaciones) {
}
