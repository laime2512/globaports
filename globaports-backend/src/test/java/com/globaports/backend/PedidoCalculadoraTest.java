package com.globaports.backend;

import com.globaports.backend.domain.Zona;
import com.globaports.backend.entity.CatalogoItem;
import com.globaports.backend.entity.Categoria;
import com.globaports.backend.exception.ReglaNegocioException;
import com.globaports.backend.service.PedidoCalculadora;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Reproduce el cotizador de ejemplo del Excel (zona Rural): suma 7585, +1 de comisión = 7586, redondeado 7590. */
class PedidoCalculadoraTest {

    private static Categoria cat(String cod, String solo, String barUrb, String insUrb, String insRur, String barRur) {
        Categoria c = new Categoria();
        c.setCodigo(cod);
        c.setTarifaSoloHoja(new BigDecimal(solo));
        c.setTarifaBarnizUrbano(new BigDecimal(barUrb));
        c.setTarifaInstalUrbano(new BigDecimal(insUrb));
        c.setTarifaInstalRural(new BigDecimal(insRur));
        c.setTarifaBarnizRural(new BigDecimal(barRur));
        return c;
    }

    private static CatalogoItem item(Categoria c, String base) {
        CatalogoItem i = new CatalogoItem();
        i.setCategoria(c);
        i.setPrecioBase(new BigDecimal(base));
        i.setPrecioConFactura(new BigDecimal(base).multiply(new BigDecimal("1.13")).setScale(2, java.math.RoundingMode.HALF_UP));
        return i;
    }

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }

    private static final Categoria MARCO = cat("MARCO", "0", "100", "80", "100", "120");
    private static final Categoria PLACA = cat("PLACA", "300", "350", "100", "130", "350");
    private static final Categoria MACIZA = cat("P_MACIZA", "300", "350", "100", "130", "350");
    private static final Categoria VENTANA = cat("VENTANA", "300", "0", "0", "0", "0");

    @Test
    void marcoSeCobraPorMetroLineal() {
        var l = PedidoCalculadora.linea(item(MARCO, "180"), false, false, false, false, Zona.RURAL, bd("100"), bd("100"), 1);
        assertEquals(bd("3.00"), l.medida());
        assertEquals(bd("540.00"), l.subtotal());
        var l2 = PedidoCalculadora.linea(item(MARCO, "110"), false, false, false, false, Zona.RURAL, bd("200"), bd("100"), 1);
        assertEquals(bd("550.00"), l2.subtotal());
    }

    @Test
    void placaSoloHojaBarnizadoInstalacionRural() {
        // 750*4 m2 - 300*2 + (350+130)*2 = 3360
        var l = PedidoCalculadora.linea(item(PLACA, "750"), false, true, true, true, Zona.RURAL, bd("200"), bd("100"), 2);
        assertEquals(bd("4.00"), l.medida());
        assertEquals(bd("600.00"), l.descuentoSoloHoja());
        assertEquals(bd("3360.00"), l.subtotal());
    }

    @Test
    void macizaConMedidaDecimal() {
        // 1100*1.8 + 350 + 130 = 2460
        var l = PedidoCalculadora.linea(item(MACIZA, "1100"), false, false, true, true, Zona.RURAL, bd("200"), bd("90"), 1);
        assertEquals(bd("2460.00"), l.subtotal());
    }

    @Test
    void zonaUrbanaUsaOtrasTarifas() {
        // urbano: barniz 350 + instalacion 100
        var l = PedidoCalculadora.linea(item(MACIZA, "1100"), false, false, true, true, Zona.URBANO, bd("200"), bd("90"), 1);
        assertEquals(bd("2430.00"), l.subtotal());
    }

    @Test
    void ejemploCompletoDelExcel() {
        BigDecimal suma = BigDecimal.ZERO;
        suma = suma.add(PedidoCalculadora.linea(item(MARCO, "180"), false, false, false, false, Zona.RURAL, bd("100"), bd("100"), 1).subtotal());
        suma = suma.add(PedidoCalculadora.linea(item(MARCO, "110"), false, false, false, false, Zona.RURAL, bd("200"), bd("100"), 1).subtotal());
        suma = suma.add(PedidoCalculadora.linea(item(PLACA, "750"), false, true, true, true, Zona.RURAL, bd("200"), bd("100"), 2).subtotal());
        suma = suma.add(PedidoCalculadora.linea(item(MACIZA, "1100"), false, false, true, true, Zona.RURAL, bd("200"), bd("90"), 1).subtotal());
        suma = suma.add(PedidoCalculadora.linea(item(VENTANA, "675"), false, false, false, false, Zona.RURAL, bd("100"), bd("100"), 1).subtotal());
        assertEquals(bd("7585.00"), suma);
        assertEquals(bd("7586.00"), PedidoCalculadora.total(suma, bd("1"), false, BigDecimal.ZERO, BigDecimal.ZERO));
        assertEquals(bd("7590.00"), PedidoCalculadora.total(suma, bd("1"), true, BigDecimal.ZERO, BigDecimal.ZERO));
    }

    @Test
    void conFacturaUsaListaConFactura() {
        var l = PedidoCalculadora.linea(item(PLACA, "750"), true, false, false, false, Zona.URBANO, bd("100"), bd("100"), 1);
        assertEquals(bd("847.50"), l.subtotal());
    }

    @Test
    void totalAplicaDescuentoYEnvio() {
        assertEquals(bd("3590.00"), PedidoCalculadora.total(bd("3510.00"), BigDecimal.ZERO, false, BigDecimal.ZERO, bd("80.00")));
        assertEquals(bd("3080.00"), PedidoCalculadora.total(bd("3510.00"), BigDecimal.ZERO, false, bd("510.00"), bd("80.00")));
    }

    @Test
    void rechazaOpcionesSinTarifa() {
        assertThrows(ReglaNegocioException.class, () ->
                PedidoCalculadora.linea(item(VENTANA, "675"), false, false, true, false, Zona.URBANO, bd("100"), bd("100"), 1));
        assertThrows(ReglaNegocioException.class, () ->
                PedidoCalculadora.linea(item(MARCO, "110"), false, true, false, false, Zona.URBANO, bd("100"), bd("100"), 1));
    }

    @Test
    void rechazaMedidasFaltantes() {
        assertThrows(ReglaNegocioException.class, () ->
                PedidoCalculadora.linea(item(PLACA, "750"), false, false, false, false, Zona.URBANO, bd("0"), bd("100"), 1));
    }

    @Test
    void lineaCongeladaNoDependeDelPrecioActualDelCatalogo() {
        // PLACA 2x1 m, cant 2, solo hoja + barniz + instalacion rural = 3360 con precio 750
        var l = PedidoCalculadora.linea(item(PLACA, "750"), false, true, true, true, Zona.RURAL, bd("200"), bd("100"), 2);
        // el catalogo sube a 900, pero la linea guardada conserva 750 (mismas medidas -> mismo subtotal)
        var c = PedidoCalculadora.lineaCongelada("PLACA", l.precioMedida(), l.descuentoSoloHoja(), l.barnizado(),
                l.instalacion(), bd("200"), bd("100"), 2);
        assertEquals(l.subtotal(), c.subtotal());
        // con medidas finales distintas (2.1 m) solo cambia la parte por m2: 750*4.2 - 600 + 700 + 260
        var c2 = PedidoCalculadora.lineaCongelada("PLACA", l.precioMedida(), l.descuentoSoloHoja(), l.barnizado(),
                l.instalacion(), bd("210"), bd("100"), 2);
        assertEquals(bd("3510.00"), c2.subtotal().subtract(bd("0")).setScale(2));
    }
}
