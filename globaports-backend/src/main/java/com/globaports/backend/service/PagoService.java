package com.globaports.backend.service;

import com.globaports.backend.domain.*;
import com.globaports.backend.dto.AnularPagoRequest;
import com.globaports.backend.dto.PagoDTO;
import com.globaports.backend.dto.PagoResultadoDTO;
import com.globaports.backend.dto.RegistrarPagoRequest;
import com.globaports.backend.entity.Pedido;
import com.globaports.backend.entity.PedidoPago;
import com.globaports.backend.exception.ConflictoException;
import com.globaports.backend.exception.RecursoNoEncontradoException;
import com.globaports.backend.exception.ReglaNegocioException;
import com.globaports.backend.mapper.DtoMapper;
import com.globaports.backend.repository.PedidoPagoRepository;
import com.globaports.backend.repository.PedidoRepository;
import com.globaports.backend.repository.UsuarioRepository;
import com.globaports.backend.security.AuthUser;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PagoService {

    private final PedidoPagoRepository pagoRepository;
    private final PedidoRepository pedidoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CorrelativoService correlativoService;
    private final EntityManager em;

    @Transactional
    public PagoResultadoDTO registrar(RegistrarPagoRequest req, AuthUser user) {
        // FOR UPDATE: dos cobros simultáneos sobre el mismo pedido no pueden pasarse del saldo
        Pedido pedido = pedidoRepository.findByIdParaActualizar(req.pedidoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado: " + req.pedidoId()));
        PedidoAcceso.verificar(pedido, user);
        PedidoPago pago = registrarEnPedido(pedido, req.metodoPago(), req.monto(), req.referenciaComprobante(),
                req.bancoOrigen(), req.observaciones(), user);
        return DtoMapper.pagoResultado(pago, pedido);
    }

    /** Reutilizado por PedidoService para el adelanto inicial. El pedido debe venir bloqueado/gestionado. */
    @Transactional
    public PedidoPago registrarEnPedido(Pedido pedido, MetodoPago metodo, BigDecimal monto, String referencia,
                                        String banco, String observaciones, AuthUser user) {
        if (pedido.getTipoDocumento() == TipoDocumento.COTIZACION || pedido.getEstadoActual() == EstadoPedido.COTIZACION) {
            throw new ReglaNegocioException("Una cotización no admite pagos: conviértala primero en pedido");
        }
        if (pedido.getEstadoActual() == EstadoPedido.ANULADO) {
            throw new ReglaNegocioException("El pedido está anulado y no admite pagos");
        }
        if (metodo != MetodoPago.EFECTIVO && (referencia == null || referencia.isBlank())) {
            throw new ReglaNegocioException("El método " + metodo + " requiere la referencia del comprobante");
        }

        BigDecimal saldo = pedido.calcularSaldo();
        if (saldo.signum() <= 0) {
            throw new ReglaNegocioException("El pedido ya está totalmente pagado");
        }
        if (monto.compareTo(saldo) > 0) {
            throw new ReglaNegocioException("El monto (" + monto + ") supera el saldo pendiente (" + saldo + ")");
        }

        TipoPago tipo;
        if (monto.compareTo(saldo) == 0) {
            tipo = TipoPago.SALDO_FINAL;
        } else if (pedido.getTotalPagado().signum() == 0) {
            tipo = TipoPago.ADELANTO;
        } else {
            tipo = TipoPago.ABONO_PARCIAL;
        }

        PedidoPago pago = new PedidoPago();
        pago.setCodigoRecibo(correlativoService.siguiente("REC"));
        pago.setPedidoId(pedido.getIdPedido());
        pago.setTipoPago(tipo);
        pago.setMetodoPago(metodo);
        pago.setMonto(monto);
        pago.setReferenciaComprobante(referencia);
        pago.setBancoOrigen(banco);
        pago.setUsuarioCobro(usuarioRepository.getReferenceById(user.userId()));
        pago.setObservaciones(observaciones);

        PedidoPago guardado = pagoRepository.saveAndFlush(pago);
        // El TRIGGER de PostgreSQL recalcula total_pagado / estado_pago: se relee el pedido
        em.refresh(pedido);
        return guardado;
    }

    @Transactional
    public PagoResultadoDTO anular(Long pagoId, AnularPagoRequest req, AuthUser user) {
        PedidoPago pago = pagoRepository.findById(pagoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pago no encontrado: " + pagoId));
        Pedido pedido = pedidoRepository.findByIdParaActualizar(pago.getPedidoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado: " + pago.getPedidoId()));

        if (pago.getEstadoRecibo() == EstadoRecibo.ANULADO) {
            throw new ConflictoException("El recibo " + pago.getCodigoRecibo() + " ya está anulado");
        }
        if (pedido.getEstadoActual() == EstadoPedido.ENTREGADO && !user.esAdmin()) {
            throw new ReglaNegocioException("No se puede anular un pago de un pedido ya entregado");
        }

        pago.setEstadoRecibo(EstadoRecibo.ANULADO);
        pago.setMotivoAnulacion(req.motivo().trim());
        pagoRepository.saveAndFlush(pago);   // el trigger recalcula el saldo
        em.refresh(pedido);
        return DtoMapper.pagoResultado(pago, pedido);
    }

    @Transactional(readOnly = true)
    public List<PagoDTO> listarPorPedido(String pedidoId, AuthUser user) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado: " + pedidoId));
        PedidoAcceso.verificar(pedido, user);
        return pagoRepository.findByPedidoIdOrderByFechaPagoDescIdDesc(pedidoId).stream().map(DtoMapper::pago).toList();
    }
}
