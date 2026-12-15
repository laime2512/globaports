package com.globaports.backend.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Máquina de estados del pedido. Es la única fuente de verdad de:
 *  - qué transiciones son válidas
 *  - qué permiso RBAC exige entrar a cada estado
 */
public enum EstadoPedido {
    COTIZACION, INGRESO, EN_PRODUCCION, CONTROL_CALIDAD, LISTO_ENTREGA, ENTREGADO, ANULADO;

    private static final Map<EstadoPedido, Set<EstadoPedido>> TRANSICIONES = new EnumMap<>(EstadoPedido.class);

    static {
        TRANSICIONES.put(COTIZACION, EnumSet.of(INGRESO, ANULADO));
        TRANSICIONES.put(INGRESO, EnumSet.of(EN_PRODUCCION, ANULADO));
        TRANSICIONES.put(EN_PRODUCCION, EnumSet.of(CONTROL_CALIDAD, ANULADO));
        TRANSICIONES.put(CONTROL_CALIDAD, EnumSet.of(LISTO_ENTREGA, EN_PRODUCCION)); // reproceso
        TRANSICIONES.put(LISTO_ENTREGA, EnumSet.of(ENTREGADO));
        TRANSICIONES.put(ENTREGADO, EnumSet.noneOf(EstadoPedido.class));
        TRANSICIONES.put(ANULADO, EnumSet.noneOf(EstadoPedido.class));
    }

    public boolean puedePasarA(EstadoPedido destino) {
        return TRANSICIONES.get(this).contains(destino);
    }

    public boolean esFinal() {
        return TRANSICIONES.get(this).isEmpty();
    }

    /** Permiso (tabla permisos) necesario para mover un pedido HACIA este estado. */
    public String permisoRequerido() {
        return switch (this) {
            case COTIZACION, INGRESO -> "PEDIDO_CREAR";
            case EN_PRODUCCION -> "PEDIDO_ESTADO_PRODUCCION";
            case CONTROL_CALIDAD, LISTO_ENTREGA -> "PEDIDO_ESTADO_CALIDAD";
            case ENTREGADO -> "PEDIDO_ESTADO_ENTREGADO";
            case ANULADO -> "PEDIDO_ANULAR";
        };
    }
}
