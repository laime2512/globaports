package com.globaports.backend;

import com.globaports.backend.domain.EstadoPedido;
import org.junit.jupiter.api.Test;

import static com.globaports.backend.domain.EstadoPedido.*;
import static org.junit.jupiter.api.Assertions.*;

class EstadoPedidoTest {

    @Test
    void flujoNormalEsValido() {
        assertTrue(COTIZACION.puedePasarA(INGRESO));
        assertTrue(INGRESO.puedePasarA(EN_PRODUCCION));
        assertTrue(EN_PRODUCCION.puedePasarA(CONTROL_CALIDAD));
        assertTrue(CONTROL_CALIDAD.puedePasarA(LISTO_ENTREGA));
        assertTrue(LISTO_ENTREGA.puedePasarA(ENTREGADO));
    }

    @Test
    void reprocesoVuelveAProduccion() {
        assertTrue(CONTROL_CALIDAD.puedePasarA(EN_PRODUCCION));
    }

    @Test
    void noSePuedeSaltarEtapasNiRetroceder() {
        assertFalse(INGRESO.puedePasarA(ENTREGADO));
        assertFalse(INGRESO.puedePasarA(LISTO_ENTREGA));
        assertFalse(EN_PRODUCCION.puedePasarA(INGRESO));
        assertFalse(LISTO_ENTREGA.puedePasarA(EN_PRODUCCION));
    }

    @Test
    void estadosFinalesNoTienenSalida() {
        for (EstadoPedido destino : EstadoPedido.values()) {
            assertFalse(ENTREGADO.puedePasarA(destino));
            assertFalse(ANULADO.puedePasarA(destino));
        }
        assertTrue(ENTREGADO.esFinal());
        assertTrue(ANULADO.esFinal());
    }

    @Test
    void permisosPorEstadoCoincidenConElSeedSql() {
        assertEquals("PEDIDO_ESTADO_PRODUCCION", EN_PRODUCCION.permisoRequerido());
        assertEquals("PEDIDO_ESTADO_CALIDAD", CONTROL_CALIDAD.permisoRequerido());
        assertEquals("PEDIDO_ESTADO_CALIDAD", LISTO_ENTREGA.permisoRequerido());
        assertEquals("PEDIDO_ESTADO_ENTREGADO", ENTREGADO.permisoRequerido());
        assertEquals("PEDIDO_ANULAR", ANULADO.permisoRequerido());
    }
}
