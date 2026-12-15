package com.globaports.backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** DTOs del módulo de producción: solo la cola de pedidos que están en planta. */
public final class ProduccionDTO {
    private ProduccionDTO() {
    }

    public record Cola(String idPedido, String estadoActual, String prioridad, String cliente,
                       LocalDate fechaEntregaComprometida, LocalDateTime fechaInicioProduccion,
                       long unidades, boolean atrasado) {
    }
}
