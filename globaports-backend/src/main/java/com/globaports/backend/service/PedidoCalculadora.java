package com.globaports.backend.service;

import com.globaports.backend.domain.Zona;
import com.globaports.backend.entity.CatalogoItem;
import com.globaports.backend.entity.Categoria;
import com.globaports.backend.exception.ReglaNegocioException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Reglas de cálculo puras (sin Spring ni BD), replicando el Excel "COTIZADOR":
 * <pre>
 *   medida  : MARCO (alto*2 + ancho)*cant [ml] | CUBREJUNTA alto*cant [ml] | ZOCALO ancho*cant [ml]
 *             resto (puertas, ventanas, vidrieras): alto*ancho*cant [m2]
 *   línea   = precioMedida * medida  -  soloHoja*cant  +  (barniz + instalación)*cant
 *   total   = redondeo?( suma líneas + comisión )  - descuento + envío
 * </pre>
 * Alto y ancho se reciben en CENTÍMETROS (como la BD); el Excel los digita en metros.
 */
public final class PedidoCalculadora {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal DIEZ_MIL = BigDecimal.valueOf(10_000);

    private PedidoCalculadora() {
    }

    /** Resultado del cálculo de una línea. {@code medida} está redondeada a 2 decimales solo para mostrar/guardar. */
    public record Linea(BigDecimal medida, BigDecimal precioMedida, BigDecimal descuentoSoloHoja,
                        BigDecimal barnizado, BigDecimal instalacion, BigDecimal subtotal) {
        /** Precio por unidad (informativo; el subtotal es el valor de verdad). */
        public BigDecimal precioUnitario(int cantidad) {
            return subtotal.divide(BigDecimal.valueOf(cantidad), 2, RoundingMode.HALF_UP);
        }
    }

    public static boolean usaLongitud(String categoriaCodigo) {
        return "MARCO".equals(categoriaCodigo) || "CUBREJUNTA".equals(categoriaCodigo) || "ZOCALO".equals(categoriaCodigo);
    }

    /** Qué medidas hacen falta para cotizar esa categoría. */
    public static boolean requiereAlto(String categoriaCodigo) {
        return !"ZOCALO".equals(categoriaCodigo);
    }

    public static boolean requiereAncho(String categoriaCodigo) {
        return !"CUBREJUNTA".equals(categoriaCodigo);
    }

    /** Medida exacta (m2 o ml) SIN redondear, escala 6. */
    static BigDecimal medidaExacta(String cat, BigDecimal altoCm, BigDecimal anchoCm, int cantidad) {
        BigDecimal cant = BigDecimal.valueOf(cantidad);
        BigDecimal alto = nz(altoCm);
        BigDecimal ancho = nz(anchoCm);
        return switch (cat) {
            case "MARCO" -> alto.multiply(BigDecimal.TWO).add(ancho).multiply(cant).divide(CIEN, 6, RoundingMode.HALF_UP);
            case "CUBREJUNTA" -> alto.multiply(cant).divide(CIEN, 6, RoundingMode.HALF_UP);
            case "ZOCALO" -> ancho.multiply(cant).divide(CIEN, 6, RoundingMode.HALF_UP);
            default -> alto.multiply(ancho).multiply(cant).divide(DIEZ_MIL, 6, RoundingMode.HALF_UP);
        };
    }

    /** Medida redondeada a 2 decimales (lo que se muestra y se guarda en area_total). */
    public static BigDecimal medida(String cat, BigDecimal altoCm, BigDecimal anchoCm, int cantidad) {
        return medidaExacta(cat, altoCm, anchoCm, cantidad).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal tarifaBarniz(Categoria c, Zona z) {
        return z == Zona.RURAL ? c.getTarifaBarnizRural() : c.getTarifaBarnizUrbano();
    }

    public static BigDecimal tarifaInstalacion(Categoria c, Zona z) {
        return z == Zona.RURAL ? c.getTarifaInstalRural() : c.getTarifaInstalUrbano();
    }

    /** Valida que las medidas necesarias para la categoría sean positivas. */
    public static void validarMedidas(String cat, BigDecimal altoCm, BigDecimal anchoCm) {
        if (requiereAlto(cat) && (altoCm == null || altoCm.signum() <= 0)) {
            throw new ReglaNegocioException("Falta el alto del ítem de categoría " + cat);
        }
        if (requiereAncho(cat) && (anchoCm == null || anchoCm.signum() <= 0)) {
            throw new ReglaNegocioException("Falta el ancho del ítem de categoría " + cat);
        }
    }

    public static Linea linea(CatalogoItem item, boolean conFactura, boolean soloHoja, boolean barniz, boolean instalacion,
                              Zona zona, BigDecimal altoCm, BigDecimal anchoCm, int cantidad) {
        Categoria cat = item.getCategoria();
        String codCat = cat.getCodigo();
        validarMedidas(codCat, altoCm, anchoCm);
        BigDecimal cant = BigDecimal.valueOf(cantidad);

        BigDecimal precioMedida = conFactura ? item.getPrecioConFactura() : item.getPrecioBase();
        BigDecimal base = precioMedida.multiply(medidaExacta(codCat, altoCm, anchoCm, cantidad))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal descSoloHoja = BigDecimal.ZERO.setScale(2);
        if (soloHoja) {
            if (cat.getTarifaSoloHoja().signum() <= 0) {
                throw new ReglaNegocioException("La categoría " + codCat + " no admite 'solo hoja'");
            }
            descSoloHoja = cat.getTarifaSoloHoja().multiply(cant).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal barnizado = BigDecimal.ZERO.setScale(2);
        if (barniz) {
            BigDecimal t = tarifaBarniz(cat, zona);
            if (t.signum() <= 0) {
                throw new ReglaNegocioException("La categoría " + codCat + " no tiene tarifa de barnizado para zona " + zona);
            }
            barnizado = t.multiply(cant).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal instal = BigDecimal.ZERO.setScale(2);
        if (instalacion) {
            BigDecimal t = tarifaInstalacion(cat, zona);
            if (t.signum() <= 0) {
                throw new ReglaNegocioException("La categoría " + codCat + " no tiene tarifa de instalación para zona " + zona);
            }
            instal = t.multiply(cant).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal subtotal = base.subtract(descSoloHoja).add(barnizado).add(instal);
        return new Linea(medida(codCat, altoCm, anchoCm, cantidad), precioMedida, descSoloHoja, barnizado, instal, subtotal);
    }

    /**
     * Recalcula una línea YA cotizada con sus precios congelados (precio por medida y montos de solo hoja,
     * barnizado e instalación guardados): un cambio posterior en el catálogo no altera cotizaciones existentes;
     * solo cambian las medidas.
     */
    public static Linea lineaCongelada(String categoriaCodigo, BigDecimal precioMedida, BigDecimal descSoloHoja,
                                       BigDecimal barnizado, BigDecimal instalacion,
                                       BigDecimal altoCm, BigDecimal anchoCm, int cantidad) {
        validarMedidas(categoriaCodigo, altoCm, anchoCm);
        BigDecimal base = precioMedida.multiply(medidaExacta(categoriaCodigo, altoCm, anchoCm, cantidad))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal subtotal = base.subtract(descSoloHoja).add(barnizado).add(instalacion);
        return new Linea(medida(categoriaCodigo, altoCm, anchoCm, cantidad), precioMedida, descSoloHoja,
                barnizado, instalacion, subtotal);
    }

    /** Redondea a la decena más cercana (ROUND(x,-1) de Excel: mitades hacia arriba). */
    public static BigDecimal redondearDecena(BigDecimal v) {
        return v.setScale(-1, RoundingMode.HALF_UP).setScale(2, RoundingMode.UNNECESSARY);
    }

    /** total = [redondeo?](subtotal + comisión) - descuento + envío */
    public static BigDecimal total(BigDecimal subtotal, BigDecimal comision, boolean redondeo,
                                   BigDecimal descuento, BigDecimal envio) {
        BigDecimal base = subtotal.add(comision);
        if (redondeo) base = redondearDecena(base);
        return base.subtract(descuento).add(envio).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
