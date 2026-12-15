package com.globaports.backend.service;

import com.globaports.backend.entity.CatalogoItem;
import com.globaports.backend.exception.ApiException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Toda la aritmética de precios en un solo lugar. El cliente NUNCA envía precios: el servidor los
 * calcula desde el catálogo y los congela en el detalle (snapshot).
 *
 * Regla vigente (coincide con los datos de prueba): el precio del catálogo es por UNIDAD (puerta + marco),
 * más barnizado e instalación por unidad. Si el negocio cobrara las puertas por m2 (categorías con
 * unidad_cobro = 'm2'), este es el único método a cambiar.
 */
@Component
public class PedidoCalculator {

    private static final BigDecimal CM2_POR_M2 = BigDecimal.valueOf(10_000);

    public BigDecimal precioUnitario(CatalogoItem cat, boolean conFactura, boolean barnizado, boolean instalacion) {
        BigDecimal precio = conFactura ? cat.getPrecioConFactura() : cat.getPrecioBase();
        if (barnizado) {
            precio = precio.add(cat.getPrecioBarnizadoUnit());
        }
        if (instalacion) {
            precio = precio.add(cat.getPrecioInstalacionUnit());
        }
        return precio.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal subtotal(BigDecimal precioUnitario, int cantidad) {
        return precioUnitario.multiply(BigDecimal.valueOf(cantidad)).setScale(2, RoundingMode.HALF_UP);
    }

    /** Área total en m2 = alto × ancho × cantidad (se redondea una sola vez, al final). */
    public BigDecimal areaTotalM2(BigDecimal altoCm, BigDecimal anchoCm, int cantidad) {
        return altoCm.multiply(anchoCm).multiply(BigDecimal.valueOf(cantidad))
                .divide(CM2_POR_M2, 2, RoundingMode.HALF_UP);
    }

    public BigDecimal total(BigDecimal subtotal, BigDecimal descuento, BigDecimal envio) {
        if (descuento.compareTo(subtotal) > 0) {
            throw ApiException.unprocessable("El descuento (" + descuento + ") no puede superar el subtotal (" + subtotal + ")");
        }
        return subtotal.subtract(descuento).add(envio).setScale(2, RoundingMode.HALF_UP);
    }
}
