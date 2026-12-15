package com.globaports.backend.entity;

import com.globaports.backend.domain.EstadoFabricacionItem;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor
@Entity
@Table(name = "detalle_pedido")
public class DetallePedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codigo_item", nullable = false)
    private CatalogoItem item;

    @Column(name = "tipo_puerta", nullable = false, length = 60)
    private String tipoPuerta;

    @Column(name = "tipo_marco_especificacion", length = 150)
    private String tipoMarcoEspecificacion;

    @Column(name = "modelo_diseno", length = 100)
    private String modeloDiseno;

    @Column(name = "color_acabado", length = 120)
    private String colorAcabado;

    @Column(name = "sentido_apertura", length = 60)
    private String sentidoApertura;

    @Column(name = "ubicacion_ambiente", length = 100)
    private String ubicacionAmbiente;

    @Column(name = "alto_cm", nullable = false)
    private BigDecimal altoCm;

    @Column(name = "ancho_cm", nullable = false)
    private BigDecimal anchoCm;

    @Column(name = "espesor_hoja_mm")
    private BigDecimal espesorHojaMm = new BigDecimal("45.00");

    @Column(name = "muro_jamba_cm", nullable = false)
    private BigDecimal muroJambaCm = BigDecimal.ZERO;

    @Column(name = "solo_hoja", nullable = false)
    private Boolean soloHoja = false;

    @Column(name = "descuento_solo_hoja", nullable = false)
    private BigDecimal descuentoSoloHoja = BigDecimal.ZERO;

    @Column(name = "precio_medida_aplicado", nullable = false)
    private BigDecimal precioMedidaAplicado = BigDecimal.ZERO;

    @Column(name = "incluye_barnizado", nullable = false)
    private Boolean incluyeBarnizado = false;

    @Column(name = "costo_barnizado_aplicado", nullable = false)
    private BigDecimal costoBarnizadoAplicado = BigDecimal.ZERO;

    @Column(name = "incluye_instalacion", nullable = false)
    private Boolean incluyeInstalacion = false;

    @Column(name = "costo_instalacion_aplicado", nullable = false)
    private BigDecimal costoInstalacionAplicado = BigDecimal.ZERO;

    @Column(name = "incluye_cerradura", nullable = false)
    private Boolean incluyeCerradura = false;

    @Column(name = "detalle_herrajes", length = 150)
    private String detalleHerrajes;

    @Column(nullable = false)
    private Integer cantidad;

    @Column(name = "area_total", nullable = false)
    private BigDecimal areaTotal;

    @Column(name = "costo_unitario_snapshot", nullable = false)
    private BigDecimal costoUnitarioSnapshot;

    @Column(name = "precio_unitario", nullable = false)
    private BigDecimal precioUnitario;

    @Column(nullable = false)
    private BigDecimal subtotal;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_fabricacion_item", nullable = false, length = 25)
    private EstadoFabricacionItem estadoFabricacionItem = EstadoFabricacionItem.PENDIENTE;

    @Column(name = "notas_tecnicas_taller")
    private String notasTecnicasTaller;
}
