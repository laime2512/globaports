package com.globaports.backend.entity;

import com.globaports.backend.domain.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * IMPORTANTE:
 *  - total_pagado y estado_pago los mantiene el TRIGGER de PostgreSQL (fn_actualizar_saldo_pedido):
 *    se marcan insertable/updatable = false para que Hibernate NUNCA los pise con valores viejos.
 *  - fecha_inicio/fin_produccion y fecha_entrega_real las llena otro trigger (fn_fechas_hito_pedido).
 *  - saldo_pendiente es una columna GENERATED: no se mapea; se calcula con calcularSaldo().
 *  - @DynamicUpdate: el UPDATE solo incluye las columnas que cambiaron.
 */
@Getter @Setter @NoArgsConstructor
@Entity
@DynamicUpdate
@Table(name = "pedidos")
public class Pedido {

    @Id
    @Column(name = "id_pedido", length = 25)
    private String idPedido;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_documento", nullable = false, length = 15)
    private TipoDocumento tipoDocumento = TipoDocumento.PEDIDO;

    @Column(name = "fecha_ingreso", nullable = false)
    private LocalDateTime fechaIngreso = LocalDateTime.now();

    @Column(name = "fecha_validez_cotizacion")
    private LocalDate fechaValidezCotizacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_vendedor_id", nullable = false)
    private Usuario vendedor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Column(name = "nombre_cliente_snapshot", nullable = false, length = 200)
    private String nombreClienteSnapshot;

    @Column(name = "ci_nit_snapshot", nullable = false, length = 30)
    private String ciNitSnapshot;

    @Column(name = "celular_cliente_snapshot", nullable = false, length = 30)
    private String celularClienteSnapshot;

    @Column(name = "direccion_entrega")
    private String direccionEntrega;

    @Column(name = "requiere_envio", nullable = false)
    private Boolean requiereEnvio = false;

    @Column(name = "con_factura", nullable = false)
    private Boolean conFactura = false;

    @Column(name = "numero_factura", length = 50)
    private String numeroFactura;

    @Column(name = "subtotal_productos", nullable = false)
    private BigDecimal subtotalProductos = BigDecimal.ZERO;

    @Column(name = "descuento_global", nullable = false)
    private BigDecimal descuentoGlobal = BigDecimal.ZERO;

    @Column(name = "costo_envio", nullable = false)
    private BigDecimal costoEnvio = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Zona zona = Zona.URBANO;

    @Column(nullable = false)
    private BigDecimal comision = BigDecimal.ZERO;

    @Column(nullable = false)
    private Boolean redondeo = false;

    @Column(name = "planilla_confirmada", nullable = false)
    private Boolean planillaConfirmada = false;

    @Column(name = "total_pedido", nullable = false)
    private BigDecimal totalPedido = BigDecimal.ZERO;

    @Column(name = "total_pagado", insertable = false, updatable = false)
    private BigDecimal totalPagado = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_pago", insertable = false, updatable = false, length = 20)
    private EstadoPago estadoPago = EstadoPago.PENDIENTE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Prioridad prioridad = Prioridad.NORMAL;

    @Column(name = "fecha_entrega_comprometida", nullable = false)
    private LocalDate fechaEntregaComprometida;

    @Column(name = "fecha_inicio_produccion")
    private LocalDateTime fechaInicioProduccion;

    @Column(name = "fecha_fin_produccion")
    private LocalDateTime fechaFinProduccion;

    @Column(name = "fecha_entrega_real")
    private LocalDateTime fechaEntregaReal;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_actual", nullable = false, length = 25)
    private EstadoPedido estadoActual = EstadoPedido.INGRESO;

    @Column(name = "motivo_anulacion")
    private String motivoAnulacion;

    @Column(name = "observaciones_generales")
    private String observacionesGenerales;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<DetallePedido> detalles = new ArrayList<>();

    public BigDecimal calcularSaldo() {
        return totalPedido.subtract(totalPagado);
    }

    public void agregarDetalle(DetallePedido d) {
        d.setPedido(this);
        detalles.add(d);
    }
}
