package com.globaports.backend.entity;

import com.globaports.backend.domain.EstadoRegistro;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor
@Entity
@Table(name = "categorias")
public class Categoria {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @Column(nullable = false, unique = true, length = 80)
    private String nombre;

    private String descripcion;

    @Column(name = "unidad_cobro", nullable = false, length = 10)
    private String unidadCobro;

    @Column(name = "requiere_fabricacion", nullable = false)
    private Boolean requiereFabricacion = true;

    @Column(name = "tarifa_solo_hoja", nullable = false)
    private BigDecimal tarifaSoloHoja = BigDecimal.ZERO;

    @Column(name = "tarifa_barniz_urbano", nullable = false)
    private BigDecimal tarifaBarnizUrbano = BigDecimal.ZERO;

    @Column(name = "tarifa_barniz_rural", nullable = false)
    private BigDecimal tarifaBarnizRural = BigDecimal.ZERO;

    @Column(name = "tarifa_instal_urbano", nullable = false)
    private BigDecimal tarifaInstalUrbano = BigDecimal.ZERO;

    @Column(name = "tarifa_instal_rural", nullable = false)
    private BigDecimal tarifaInstalRural = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoRegistro estado = EstadoRegistro.ACTIVO;
}
