package com.globaports.backend;

import com.globaports.backend.entity.CatalogoItem;
import com.globaports.backend.exception.ApiException;
import com.globaports.backend.service.PedidoCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Los números salen de los datos de prueba del SQL (PED-2026-0001 y PED-2026-0002). */
class PedidoCalculatorTest {

    private final PedidoCalculator calc = new PedidoCalculator();

    private CatalogoItem item(String base, String factura, String barniz, String inst) {
        CatalogoItem c = new CatalogoItem();
        c.setPrecioBase(new BigDecimal(base));
        c.setPrecioConFactura(new BigDecimal(factura));
        c.setPrecioBarnizadoUnit(new BigDecimal(barniz));
        c.setPrecioInstalacionUnit(new BigDecimal(inst));
        return c;
    }

    @Test
    void puertaMacizaSinFacturaConBarnizadoEInstalacion() {
        CatalogoItem cat003 = item("2100.00", "2430.00", "320.00", "200.00");
        assertEquals(new BigDecimal("2620.00"), calc.precioUnitario(cat003, false, true, true));
    }

    @Test
    void conFacturaUsaElPrecioConFactura() {
        CatalogoItem cat002 = item("950.00", "1100.00", "180.00", "140.00");
        assertEquals(new BigDecimal("1100.00"), calc.precioUnitario(cat002, true, false, false));
    }

    @Test
    void subtotalDeDiezPuertas() {
        assertEquals(new BigDecimal("11000.00"), calc.subtotal(new BigDecimal("1100.00"), 10));
    }

    @Test
    void areaTotalCoincideConElSql() {
        // 210 x 85 cm x 10 unidades = 17.85 m2 ; 210 x 95 cm x 1 = 1.995 -> 2.00
        assertEquals(new BigDecimal("17.85"), calc.areaTotalM2(new BigDecimal("210"), new BigDecimal("85"), 10));
        assertEquals(new BigDecimal("2.00"), calc.areaTotalM2(new BigDecimal("210"), new BigDecimal("95"), 1));
    }

    @Test
    void totalAplicaDescuentoYEnvio() {
        assertEquals(new BigDecimal("3590.00"),
                calc.total(new BigDecimal("3510.00"), BigDecimal.ZERO, new BigDecimal("80.00")));
        assertEquals(new BigDecimal("3480.00"),
                calc.total(new BigDecimal("3510.00"), new BigDecimal("110.00"), new BigDecimal("80.00")));
    }

    @Test
    void descuentoMayorAlSubtotalSeRechaza() {
        assertThrows(ApiException.class,
                () -> calc.total(new BigDecimal("100.00"), new BigDecimal("150.00"), BigDecimal.ZERO));
    }
}
