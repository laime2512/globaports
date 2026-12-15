package com.globaports.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter @Setter
@Entity
@Table(name = "orden_produccion_etapas")
public class OrdenProduccionEtapa {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pedido_id", nullable = false, length = 25, updatable = false)
    private String pedidoId;

    @Column(name = "detalle_pedido_id")
    private Long detallePedidoId;

    @Column(nullable = false, length = 30, updatable = false)
    private String etapa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "operario_asignado_id")
    private Usuario operario;

    @Column(name = "estado_etapa", nullable = false, length = 20)
    private String estadoEtapa = "PENDIENTE";

    @Column(name = "fecha_inicio")
    private LocalDateTime fechaInicio;

    @Column(name = "fecha_fin")
    private LocalDateTime fechaFin;

    @Column(name = "cantidad_merma", nullable = false)
    private Integer cantidadMerma = 0;

    @Column(name = "observaciones_planta")
    private String observacionesPlanta;
}
