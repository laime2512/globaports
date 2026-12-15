package com.globaports.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Existe para que Hibernate valide al arrancar que el parche 02_parche_v3_1.sql fue aplicado. */
@Getter @Setter @NoArgsConstructor
@Entity
@Table(name = "correlativos")
public class Correlativo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10)
    private String tipo;

    @Column(nullable = false)
    private Integer anio;

    @Column(nullable = false)
    private Integer ultimo;
}
