package com.globaports.backend.domain;

/** El orden de declaración ES el orden de la línea de producción. */
public enum EtapaProduccion {
    CORTE_DIMENSIONADO, ARMADO_ENSAMBLE, LIJADO_PREPARACION,
    BARNIZADO_PINTURA, CONTROL_CALIDAD, EMBALAJE_DESPACHO
}
