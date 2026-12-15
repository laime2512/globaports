package com.globaports.backend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Códigos consecutivos por tipo y año (PED-2026-0004). Un único INSERT..ON CONFLICT..RETURNING es atómico:
 * dos usuarios simultáneos nunca reciben el mismo número (los UUID recortados sí podían chocar).
 * Si la transacción que lo pidió falla, el número se revierte junto con ella (sin huecos).
 */
@Service
@RequiredArgsConstructor
public class CodigoService {

    private static final String SQL = """
            INSERT INTO contadores_documento (tipo, anio, ultimo) VALUES (?, ?, 1)
            ON CONFLICT (tipo, anio) DO UPDATE SET ultimo = contadores_documento.ultimo + 1
            RETURNING ultimo
            """;

    private final JdbcTemplate jdbc;

    @Transactional(propagation = Propagation.MANDATORY)
    public String siguiente(String tipo) {
        int anio = LocalDate.now().getYear();
        Long n = jdbc.queryForObject(SQL, Long.class, tipo, anio);
        return String.format("%s-%d-%04d", tipo, anio, n);
    }
}
