package com.globaports.backend.repository;

import com.globaports.backend.entity.Correlativo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CorrelativoRepository extends JpaRepository<Correlativo, Long> {

    /**
     * Upsert atómico. La fila queda bloqueada por esta transacción hasta el COMMIT,
     * así que dos transacciones nunca obtienen el mismo número.
     */
    @Modifying
    @Query(value = """
        INSERT INTO correlativos (tipo, anio, ultimo) VALUES (:tipo, :anio, 1)
        ON CONFLICT (tipo, anio) DO UPDATE SET ultimo = correlativos.ultimo + 1
        """, nativeQuery = true)
    void incrementar(@Param("tipo") String tipo, @Param("anio") int anio);

    @Query("select c.ultimo from Correlativo c where c.tipo = :tipo and c.anio = :anio")
    int ultimo(@Param("tipo") String tipo, @Param("anio") int anio);
}
