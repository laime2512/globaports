package com.globaports.backend.entity;

import com.globaports.backend.domain.EstadoRegistro;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
@Entity
@Table(name = "modulos_menu")
public class ModuloMenu {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String codigo;

    @Column(nullable = false, length = 80)
    private String etiqueta;

    @Column(name = "ruta_frontend", nullable = false, length = 150)
    private String rutaFrontend;

    @Column(length = 60)
    private String icono;

    @Column(name = "padre_id")
    private Long padreId;

    @Column(nullable = false)
    private Integer orden = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoRegistro estado = EstadoRegistro.ACTIVO;
}
