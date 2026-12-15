package com.globaports.backend.entity;

import com.globaports.backend.domain.EstadoRecibo;
import com.globaports.backend.domain.MetodoPago;
import com.globaports.backend.domain.TipoPago;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor
@Entity
@Table(name = "pedido_pagos")
public class PedidoPago {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo_recibo", nullable = false, unique = true, length = 25)
    private String codigoRecibo;

    @Column(name = "pedido_id", nullable = false, length = 25)
    private String pedidoId;

    @Column(name = "fecha_pago", nullable = false)
    private LocalDateTime fechaPago = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_pago", nullable = false, length = 20)
    private TipoPago tipoPago;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_pago", nullable = false, length = 25)
    private MetodoPago metodoPago;

    @Column(nullable = false)
    private BigDecimal monto;

    @Column(name = "referencia_comprobante", length = 80)
    private String referenciaComprobante;

    @Column(name = "banco_origen", length = 80)
    private String bancoOrigen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_cobro_id", nullable = false)
    private Usuario usuarioCobro;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_recibo", nullable = false, length = 20)
    private EstadoRecibo estadoRecibo = EstadoRecibo.VALIDADO;

    @Column(name = "motivo_anulacion")
    private String motivoAnulacion;

    private String observaciones;
}
