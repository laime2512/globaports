package com.globaports.backend.service;

import com.globaports.backend.repository.CorrelativoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Genera códigos legibles y consecutivos por año: PED-2026-0001, REC-2026-0001, ... */
@Service
@RequiredArgsConstructor
public class CorrelativoService {

    private final CorrelativoRepository repository;

    /** MANDATORY: si la transacción del pedido falla, el número también se revierte (sin huecos). */
    @Transactional(propagation = Propagation.MANDATORY)
    public String siguiente(String tipo) {
        int anio = LocalDate.now().getYear();
        repository.incrementar(tipo, anio);
        int n = repository.ultimo(tipo, anio);   // lee su propio incremento (misma transacción, fila bloqueada)
        return String.format("%s-%d-%04d", tipo, anio, n);
    }
}
