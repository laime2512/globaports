package com.globaports.backend.mapper;

import com.globaports.backend.domain.EstadoPedido;
import com.globaports.backend.domain.EstadoPago;
import com.globaports.backend.dto.*;
import com.globaports.backend.entity.*;
import com.globaports.backend.security.AuthUser;

import java.util.Arrays;
import java.util.List;

/** Mapeo entidad -> DTO. Debe invocarse DENTRO de una transacción (hay relaciones LAZY). */
public final class DtoMapper {

    private DtoMapper() {
    }

    public static PedidoResumenDTO resumen(Pedido p) {
        return new PedidoResumenDTO(p.getIdPedido(), p.getTipoDocumento(), p.getFechaIngreso(),
                p.getFechaEntregaComprometida(), p.getEstadoActual(), estadoPago(p), p.getPrioridad(),
                p.getNombreClienteSnapshot(), p.getCiNitSnapshot(), p.getVendedor().getNombreCompleto(),
                p.getConFactura(), p.getTotalPedido(), p.getTotalPagado(), p.calcularSaldo());
    }

    public static PedidoDetalleDTO detalle(Pedido p, AuthUser user) {
        boolean verCostos = user.tiene("REPORTE_VER");
        List<PedidoDetalleDTO.Detalle> items = p.getDetalles().stream().map(d ->
                PedidoDetalleDTO.Detalle.builder()
                        .id(d.getId()).codigoItem(d.getItem().getCodigoItem())
                        .categoriaCodigo(d.getItem().getCategoria().getCodigo())
                        .unidadCobro(d.getItem().getCategoria().getUnidadCobro())
                        .especificacionItem(d.getItem().getEspecificacion())
                        .tipoPuerta(d.getTipoPuerta()).tipoMarcoEspecificacion(d.getTipoMarcoEspecificacion())
                        .modeloDiseno(d.getModeloDiseno()).colorAcabado(d.getColorAcabado())
                        .sentidoApertura(d.getSentidoApertura()).ubicacionAmbiente(d.getUbicacionAmbiente())
                        .altoCm(d.getAltoCm()).anchoCm(d.getAnchoCm()).espesorHojaMm(d.getEspesorHojaMm())
                        .muroJambaCm(d.getMuroJambaCm())
                        .soloHoja(d.getSoloHoja()).descuentoSoloHoja(d.getDescuentoSoloHoja())
                        .precioMedida(d.getPrecioMedidaAplicado())
                        .incluyeBarnizado(d.getIncluyeBarnizado()).costoBarnizadoAplicado(d.getCostoBarnizadoAplicado())
                        .incluyeInstalacion(d.getIncluyeInstalacion()).costoInstalacionAplicado(d.getCostoInstalacionAplicado())
                        .incluyeCerradura(d.getIncluyeCerradura()).detalleHerrajes(d.getDetalleHerrajes())
                        .cantidad(d.getCantidad()).medida(d.getAreaTotal())
                        .precioUnitario(d.getPrecioUnitario()).subtotal(d.getSubtotal())
                        .estadoFabricacionItem(d.getEstadoFabricacionItem())
                        .notasTecnicasTaller(d.getNotasTecnicasTaller())
                        .costoUnitarioSnapshot(verCostos ? d.getCostoUnitarioSnapshot() : null)
                        .build()).toList();

        List<EstadoPedido> acciones = Arrays.stream(EstadoPedido.values())
                .filter(e -> p.getEstadoActual().puedePasarA(e))
                .filter(e -> user.tiene(e.permisoRequerido()))
                .toList();

        return PedidoDetalleDTO.builder()
                .idPedido(p.getIdPedido()).tipoDocumento(p.getTipoDocumento()).fechaIngreso(p.getFechaIngreso())
                .fechaValidezCotizacion(p.getFechaValidezCotizacion())
                .vendedorId(p.getVendedor().getId()).vendedor(p.getVendedor().getNombreCompleto())
                .clienteId(p.getCliente().getId()).cliente(p.getNombreClienteSnapshot())
                .ciNit(p.getCiNitSnapshot()).celular(p.getCelularClienteSnapshot())
                .direccionEntrega(p.getDireccionEntrega()).requiereEnvio(p.getRequiereEnvio())
                .conFactura(p.getConFactura()).numeroFactura(p.getNumeroFactura())
                .zona(p.getZona()).comision(p.getComision()).redondeo(p.getRedondeo())
                .planillaConfirmada(p.getPlanillaConfirmada())
                .subtotalProductos(p.getSubtotalProductos()).descuentoGlobal(p.getDescuentoGlobal())
                .costoEnvio(p.getCostoEnvio()).totalPedido(p.getTotalPedido())
                .totalPagado(p.getTotalPagado()).saldoPendiente(p.calcularSaldo()).estadoPago(estadoPago(p))
                .prioridad(p.getPrioridad()).fechaEntregaComprometida(p.getFechaEntregaComprometida())
                .fechaInicioProduccion(p.getFechaInicioProduccion()).fechaFinProduccion(p.getFechaFinProduccion())
                .fechaEntregaReal(p.getFechaEntregaReal()).estadoActual(p.getEstadoActual())
                .motivoAnulacion(p.getMotivoAnulacion()).observacionesGenerales(p.getObservacionesGenerales())
                .accionesDisponibles(acciones).detalles(items)
                .build();
    }

    public static PagoDTO pago(PedidoPago p) {
        return new PagoDTO(p.getId(), p.getCodigoRecibo(), p.getPedidoId(), p.getFechaPago(), p.getTipoPago(),
                p.getMetodoPago(), p.getMonto(), p.getReferenciaComprobante(), p.getBancoOrigen(),
                p.getUsuarioCobro().getNombreCompleto(), p.getEstadoRecibo(), p.getMotivoAnulacion(), p.getObservaciones());
    }

    public static PagoResultadoDTO pagoResultado(PedidoPago pago, Pedido pedido) {
        return new PagoResultadoDTO(pago(pago), pedido.getTotalPedido(), pedido.getTotalPagado(),
                pedido.calcularSaldo(), estadoPago(pedido));
    }

    public static BitacoraDTO bitacora(Bitacora b) {
        return new BitacoraDTO(b.getCodigoBitacora(), b.getFechaHora(), b.getEstadoAnterior(), b.getEstadoNuevo(),
                b.getUsuario().getNombreCompleto(), b.getRolEjecutor(), b.getObservaciones());
    }

    public static ClienteDTO cliente(Cliente c) {
        return new ClienteDTO(c.getId(), c.getCiNit(), c.getNombres(), c.getApellidoPaterno(), c.getApellidoMaterno(),
                c.getRazonSocial(), c.nombreParaDocumento(), c.getCelular(), c.getTelefonoAlternativo(), c.getEmail(),
                c.getDireccionObra(), c.getTipoCliente(), c.getEstado().name());
    }

    public static CatalogoItemDTO catalogo(CatalogoItem i, boolean verCostos) {
        return new CatalogoItemDTO(i.getCodigoItem(), i.getCategoria().getCodigo(), i.getCategoria().getNombre(),
                i.getCategoria().getUnidadCobro(), i.getEspecificacion(), i.getDescripcionCompleta(),
                i.getMaterialPrincipal(), i.getPrecioBase(), i.getPrecioConFactura(), i.getTiempoEstProdDias(),
                i.getCategoria().getTarifaSoloHoja(),
                i.getCategoria().getTarifaBarnizUrbano(), i.getCategoria().getTarifaBarnizRural(),
                i.getCategoria().getTarifaInstalUrbano(), i.getCategoria().getTarifaInstalRural(),
                verCostos ? i.getCostoProduccionEst() : null);
    }

    private static EstadoPago estadoPago(Pedido p) {
        return p.getEstadoPago() != null ? p.getEstadoPago() : EstadoPago.PENDIENTE;
    }
}
