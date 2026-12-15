package com.globaports.backend.entity;

import com.globaports.backend.domain.EstadoRegistro;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor
@Entity
@Table(name = "catalogo")
public class CatalogoItem {
    @Id
    @Column(name = "codigo_item", length = 20)
    private String codigoItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @Column(nullable = false, length = 180)
    private String especificacion;

    @Column(name = "descripcion_completa")
    private String descripcionCompleta;

    @Column(name = "material_principal", length = 80)
    private String materialPrincipal;

    @Column(name = "costo_produccion_est", nullable = false)
    private BigDecimal costoProduccionEst;

    @Column(name = "precio_base", nullable = false)
    private BigDecimal precioBase;

    @Column(name = "precio_con_factura", nullable = false)
    private BigDecimal precioConFactura;

    @Column(name = "precio_barnizado_unit", nullable = false)
    private BigDecimal precioBarnizadoUnit;

    @Column(name = "precio_instalacion_unit", nullable = false)
    private BigDecimal precioInstalacionUnit;

    @Column(name = "tiempo_est_prod_dias", nullable = false)
    private Integer tiempoEstProdDias;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoRegistro estado = EstadoRegistro.ACTIVO;
}
