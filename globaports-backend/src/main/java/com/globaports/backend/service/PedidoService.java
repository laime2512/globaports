package com.globaports.backend.service;

import com.globaports.backend.config.NegocioProperties;
import com.globaports.backend.domain.*;
import com.globaports.backend.dto.*;
import com.globaports.backend.entity.*;
import com.globaports.backend.exception.RecursoNoEncontradoException;
import com.globaports.backend.exception.ReglaNegocioException;
import com.globaports.backend.mapper.DtoMapper;
import com.globaports.backend.repository.*;
import com.globaports.backend.security.AuthUser;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final CatalogoRepository catalogoRepository;
    private final UsuarioRepository usuarioRepository;
    private final BitacoraRepository bitacoraRepository;
    private final PagoService pagoService;
    private final BitacoraService bitacoraService;
    private final CorrelativoService correlativoService;
    private final NegocioProperties negocio;
    private final EntityManager em;

    // ------------------------------------------------------------------ consultas

    @Transactional(readOnly = true)
    public PaginaDTO<PedidoResumenDTO> listar(AuthUser user, EstadoPedido estado, TipoDocumento tipo, String q, Pageable pageable) {
        Long soloVendedor = user.tiene("PEDIDO_VER_TODOS") ? null : user.userId();
        return PaginaDTO.de(pedidoRepository.findAll(PedidoSpecs.filtrar(soloVendedor, estado, tipo, q), pageable)
                .map(DtoMapper::resumen));
    }

    @Transactional(readOnly = true)
    public PedidoDetalleDTO obtener(String id, AuthUser user) {
        Pedido p = pedidoRepository.findDetalleById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado: " + id));
        PedidoAcceso.verificar(p, user);
        return DtoMapper.detalle(p, user);
    }

    @Transactional(readOnly = true)
    public List<BitacoraDTO> bitacora(String id, AuthUser user) {
        Pedido p = pedidoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado: " + id));
        PedidoAcceso.verificar(p, user);
        return bitacoraRepository.findByPedidoIdOrderByFechaHoraDescIdDesc(id).stream().map(DtoMapper::bitacora).toList();
    }

    // ------------------------------------------------------------------ crear

    @Transactional
    public PedidoDetalleDTO crear(CrearPedidoRequest req, AuthUser user) {
        Usuario vendedor = usuarioRepository.findById(user.userId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        Cliente cliente = clienteRepository.findById(req.clienteId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Cliente no encontrado: " + req.clienteId()));
        if (cliente.getEstado() != EstadoRegistro.ACTIVO) {
            throw new ReglaNegocioException("El cliente está inactivo");
        }

        TipoDocumento tipo = req.tipoDocumento() != null ? req.tipoDocumento() : TipoDocumento.PEDIDO;
        boolean esCotizacion = tipo == TipoDocumento.COTIZACION;
        if (esCotizacion && req.adelantoInicial() != null) {
            throw new ReglaNegocioException("Una cotización no admite adelanto: conviértala primero en pedido");
        }
        boolean conFactura = Boolean.TRUE.equals(req.conFactura());
        boolean requiereEnvio = Boolean.TRUE.equals(req.requiereEnvio());

        String direccion = req.direccionEntrega() != null && !req.direccionEntrega().isBlank()
                ? req.direccionEntrega() : cliente.getDireccionObra();
        if (requiereEnvio && (direccion == null || direccion.isBlank())) {
            throw new ReglaNegocioException("Indique la dirección de entrega para un pedido con envío");
        }

        // Catálogo: una sola consulta para todos los ítems
        Set<String> codigos = req.items().stream().map(CrearPedidoRequest.ItemRequest::codigoItem).collect(Collectors.toSet());
        Map<String, CatalogoItem> catalogo = catalogoRepository.findAllById(codigos).stream()
                .collect(Collectors.toMap(CatalogoItem::getCodigoItem, Function.identity()));

        Pedido pedido = new Pedido();
        pedido.setIdPedido(correlativoService.siguiente(esCotizacion ? "COT" : "PED"));
        pedido.setTipoDocumento(tipo);
        pedido.setVendedor(vendedor);
        pedido.setCliente(cliente);
        pedido.setNombreClienteSnapshot(cliente.nombreParaDocumento());
        pedido.setCiNitSnapshot(cliente.getCiNit());
        pedido.setCelularClienteSnapshot(cliente.getCelular());
        pedido.setDireccionEntrega(direccion);
        pedido.setRequiereEnvio(requiereEnvio);
        pedido.setConFactura(conFactura);
        pedido.setPrioridad(req.prioridad() != null ? req.prioridad() : Prioridad.NORMAL);
        pedido.setObservacionesGenerales(req.observacionesGenerales());
        pedido.setEstadoActual(esCotizacion ? EstadoPedido.COTIZACION : EstadoPedido.INGRESO);
        pedido.setZona(req.zona() != null ? req.zona() : Zona.URBANO);
        pedido.setComision(req.comision() != null ? req.comision() : BigDecimal.ZERO);
        pedido.setRedondeo(Boolean.TRUE.equals(req.redondeo()));

        int maxDiasProduccion = 1;
        for (CrearPedidoRequest.ItemRequest it : req.items()) {
            CatalogoItem cat = catalogo.get(it.codigoItem());
            if (cat == null) {
                throw new ReglaNegocioException("El ítem de catálogo no existe: " + it.codigoItem());
            }
            if (cat.getEstado() != EstadoRegistro.ACTIVO) {
                throw new ReglaNegocioException("El ítem de catálogo está inactivo: " + it.codigoItem());
            }
            DetallePedido d = new DetallePedido();
            d.setItem(cat);
            d.setTipoPuerta(cat.getCategoria().getCodigo());
            d.setTipoMarcoEspecificacion(cat.getEspecificacion());
            d.setCantidad(it.cantidad());
            d.setSoloHoja(Boolean.TRUE.equals(it.soloHoja()));
            d.setIncluyeBarnizado(Boolean.TRUE.equals(it.incluyeBarnizado()));
            d.setIncluyeInstalacion(Boolean.TRUE.equals(it.incluyeInstalacion()));
            d.setAltoCm(it.altoCm() != null ? it.altoCm() : BigDecimal.ZERO);
            d.setAnchoCm(it.anchoCm() != null ? it.anchoCm() : BigDecimal.ZERO);
            d.setMuroJambaCm(it.muroJambaCm() != null ? it.muroJambaCm() : BigDecimal.ZERO);
            d.setModeloDiseno(it.modeloDiseno());
            d.setColorAcabado(it.colorAcabado());
            d.setSentidoApertura(it.sentidoApertura());
            d.setUbicacionAmbiente(it.ubicacionAmbiente());
            d.setIncluyeCerradura(Boolean.TRUE.equals(it.incluyeCerradura()));
            d.setDetalleHerrajes(it.detalleHerrajes());
            d.setNotasTecnicasTaller(it.notasTecnicasTaller());
            d.setCostoUnitarioSnapshot(cat.getCostoProduccionEst());
            pedido.agregarDetalle(d);
            maxDiasProduccion = Math.max(maxDiasProduccion, cat.getTiempoEstProdDias());
        }
        recalcular(pedido);

        BigDecimal descuento = req.descuentoGlobal() != null ? req.descuentoGlobal() : BigDecimal.ZERO;
        BigDecimal envio = req.costoEnvio() != null ? req.costoEnvio() : BigDecimal.ZERO;
        if (descuento.compareTo(pedido.getSubtotalProductos()) > 0) {
            throw new ReglaNegocioException("El descuento (" + descuento + ") no puede superar el subtotal ("
                    + pedido.getSubtotalProductos() + ")");
        }
        pedido.setDescuentoGlobal(descuento);
        pedido.setCostoEnvio(envio);
        recalcular(pedido);

        LocalDate hoy = LocalDate.now();
        LocalDate entrega = req.fechaEntregaComprometida() != null
                ? req.fechaEntregaComprometida() : hoy.plusDays(maxDiasProduccion);
        if (entrega.isBefore(hoy)) {
            throw new ReglaNegocioException("La fecha de entrega comprometida no puede estar en el pasado");
        }
        pedido.setFechaEntregaComprometida(entrega);
        if (esCotizacion) {
            pedido.setFechaValidezCotizacion(hoy.plusDays(negocio.diasValidezCotizacion()));
        }

        em.persist(pedido);       // persist (no save/merge): el ID es asignado y merge haría un SELECT extra
        em.flush();

        bitacoraService.registrar(pedido.getIdPedido(), null, pedido.getEstadoActual(), user, "Creación de " + tipo);

        if (req.adelantoInicial() != null) {
            var a = req.adelantoInicial();
            pagoService.registrarEnPedido(pedido, a.metodoPago(), a.monto(), a.referenciaComprobante(),
                    a.bancoOrigen(), a.observaciones(), user);
        } else {
            em.refresh(pedido);   // carga los valores por defecto/trigger (estado_pago, etc.)
        }
        return DtoMapper.detalle(pedido, user);
    }

    // ------------------------------------------------------------------ cálculo y planilla

    /** Recalcula cada línea y los totales del pedido con el modelo del Excel. */
    private void recalcular(Pedido p) {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (DetallePedido d : p.getDetalles()) {
            boolean yaCotizada = d.getPrecioMedidaAplicado() != null && d.getPrecioMedidaAplicado().signum() > 0;
            var l = yaCotizada
                    ? PedidoCalculadora.lineaCongelada(d.getItem().getCategoria().getCodigo(), d.getPrecioMedidaAplicado(),
                            d.getDescuentoSoloHoja(), d.getCostoBarnizadoAplicado(), d.getCostoInstalacionAplicado(),
                            d.getAltoCm(), d.getAnchoCm(), d.getCantidad())
                    : PedidoCalculadora.linea(d.getItem(), Boolean.TRUE.equals(p.getConFactura()),
                            Boolean.TRUE.equals(d.getSoloHoja()), Boolean.TRUE.equals(d.getIncluyeBarnizado()),
                            Boolean.TRUE.equals(d.getIncluyeInstalacion()), p.getZona(),
                            d.getAltoCm(), d.getAnchoCm(), d.getCantidad());
            d.setAreaTotal(l.medida());
            d.setPrecioMedidaAplicado(l.precioMedida());
            d.setDescuentoSoloHoja(l.descuentoSoloHoja());
            d.setCostoBarnizadoAplicado(l.barnizado());
            d.setCostoInstalacionAplicado(l.instalacion());
            d.setSubtotal(l.subtotal());
            d.setPrecioUnitario(l.precioUnitario(d.getCantidad()));
            subtotal = subtotal.add(l.subtotal());
        }
        p.setSubtotalProductos(subtotal);
        p.setTotalPedido(PedidoCalculadora.total(subtotal, p.getComision(), Boolean.TRUE.equals(p.getRedondeo()),
                p.getDescuentoGlobal(), p.getCostoEnvio()));
    }

    /** Planilla de confirmación: medidas finales y detalle por ítem; recalcula si cambian las medidas. */
    @Transactional
    public PedidoDetalleDTO guardarPlanilla(String id, PlanillaRequest req, AuthUser user) {
        Pedido p = pedidoRepository.findByIdParaActualizar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado: " + id));
        PedidoAcceso.verificar(p, user);
        if (p.getEstadoActual() != EstadoPedido.COTIZACION && p.getEstadoActual() != EstadoPedido.INGRESO) {
            throw new ReglaNegocioException("La planilla solo se edita en estado COTIZACION o INGRESO");
        }
        Map<Long, DetallePedido> porId = p.getDetalles().stream()
                .collect(Collectors.toMap(DetallePedido::getId, Function.identity()));
        for (PlanillaRequest.ItemPlanilla it : req.items()) {
            DetallePedido d = porId.get(it.detalleId());
            if (d == null) {
                throw new ReglaNegocioException("El ítem " + it.detalleId() + " no pertenece al pedido " + id);
            }
            if (it.altoCm() != null) d.setAltoCm(it.altoCm());
            if (it.anchoCm() != null) d.setAnchoCm(it.anchoCm());
            if (it.muroJambaCm() != null) d.setMuroJambaCm(it.muroJambaCm());
            d.setModeloDiseno(it.modeloDiseno());
            d.setColorAcabado(it.colorAcabado());
            d.setSentidoApertura(it.sentidoApertura());
            d.setUbicacionAmbiente(it.ubicacionAmbiente());
            if (it.incluyeCerradura() != null) d.setIncluyeCerradura(it.incluyeCerradura());
            d.setDetalleHerrajes(it.detalleHerrajes());
            d.setNotasTecnicasTaller(it.notasTecnicasTaller());
        }
        BigDecimal totalAntes = p.getTotalPedido();
        recalcular(p);
        if (p.getTotalPedido().compareTo(p.getTotalPagado()) < 0) {
            throw new ReglaNegocioException("Las nuevas medidas bajan el total a Bs. " + p.getTotalPedido()
                    + ", menos de lo ya pagado (Bs. " + p.getTotalPagado() + ")");
        }
        p.setPlanillaConfirmada(req.confirmar());
        em.flush();
        em.refresh(p);
        String obs = (req.confirmar() ? "Planilla confirmada" : "Planilla guardada")
                + (totalAntes.compareTo(p.getTotalPedido()) != 0
                ? ". Total ajustado de Bs. " + totalAntes + " a Bs. " + p.getTotalPedido() : "");
        bitacoraService.registrar(id, p.getEstadoActual(), p.getEstadoActual(), user, obs);
        return DtoMapper.detalle(p, user);
    }

    // ------------------------------------------------------------------ cambio de estado

    @Transactional
    public PedidoDetalleDTO cambiarEstado(String id, CambiarEstadoRequest req, AuthUser user) {
        Pedido p = pedidoRepository.findByIdParaActualizar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado: " + id));
        PedidoAcceso.verificar(p, user);

        EstadoPedido actual = p.getEstadoActual();
        EstadoPedido nuevo = req.nuevoEstado();

        if (!actual.puedePasarA(nuevo)) {
            throw new ReglaNegocioException("Transición no permitida: " + actual + " -> " + nuevo);
        }
        if (!user.tiene(nuevo.permisoRequerido())) {
            throw new AccessDeniedException("No tiene permiso para pasar el pedido a " + nuevo);
        }

        switch (nuevo) {
            case INGRESO -> {   // COTIZACION -> INGRESO (convertir en pedido)
                if (!Boolean.TRUE.equals(p.getPlanillaConfirmada())) {
                    throw new ReglaNegocioException("Confirme primero la planilla (medidas finales) antes de convertir en pedido");
                }
                if (p.getFechaValidezCotizacion() != null && p.getFechaValidezCotizacion().isBefore(LocalDate.now())) {
                    throw new ReglaNegocioException("La cotización venció el " + p.getFechaValidezCotizacion());
                }
                LocalDate hoy = LocalDate.now();
                if (p.getFechaEntregaComprometida().isBefore(hoy)) {
                    int dias = p.getDetalles().stream().mapToInt(d -> d.getItem().getTiempoEstProdDias()).max().orElse(1);
                    p.setFechaEntregaComprometida(hoy.plusDays(dias));
                }
                p.setTipoDocumento(TipoDocumento.PEDIDO);
                p.setFechaValidezCotizacion(null);
            }
            case EN_PRODUCCION -> {
                exigirAdelantoMinimo(p);
            }
            case ENTREGADO -> {
                if (!user.esAdmin() && p.calcularSaldo().signum() > 0) {
                    throw new ReglaNegocioException("No se puede entregar con saldo pendiente: Bs. " + p.calcularSaldo());
                }
            }
            case ANULADO -> {
                if (req.observaciones() == null || req.observaciones().isBlank()) {
                    throw new ReglaNegocioException("Indique el motivo de la anulación en 'observaciones'");
                }
                if (p.getTotalPagado().signum() > 0) {
                    throw new ReglaNegocioException("El pedido tiene pagos por Bs. " + p.getTotalPagado()
                            + ": anule/devuelva primero los recibos");
                }
                p.setMotivoAnulacion(req.observaciones().trim());
            }
            default -> { }
        }

        p.setEstadoActual(nuevo);
        em.flush();        // dispara el trigger de fechas hito
        em.refresh(p);     // lo relee para devolver fecha_inicio/fin_produccion actualizadas

        bitacoraService.registrar(id, actual, nuevo, user, req.observaciones());
        return DtoMapper.detalle(p, user);
    }

    private void exigirAdelantoMinimo(Pedido p) {
        BigDecimal pct = negocio.porcentajeAdelantoProduccion();
        if (pct == null || pct.signum() <= 0) return;
        BigDecimal minimo = p.getTotalPedido().multiply(pct).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        if (p.getTotalPagado().compareTo(minimo) < 0) {
            throw new ReglaNegocioException("Para pasar a producción se requiere un adelanto mínimo de Bs. " + minimo
                    + " (" + pct.stripTrailingZeros().toPlainString() + "%). Pagado: Bs. " + p.getTotalPagado());
        }
    }
}
