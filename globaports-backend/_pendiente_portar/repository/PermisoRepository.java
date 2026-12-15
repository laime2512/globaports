package com.globaports.backend.repository;

import com.globaports.backend.entity.Permiso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PermisoRepository extends JpaRepository<Permiso, Long> {

    @Query(value = """
            SELECT p.codigo FROM permisos p
            JOIN rol_permisos rp ON p.id = rp.permiso_id
            WHERE rp.rol_id = :rolId
            """, nativeQuery = true)
    List<String> findCodigosByRolId(@Param("rolId") Long rolId);
}
