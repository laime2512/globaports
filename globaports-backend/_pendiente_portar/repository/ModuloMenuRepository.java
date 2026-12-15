package com.globaports.backend.repository;

import com.globaports.backend.entity.ModuloMenu;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ModuloMenuRepository extends JpaRepository<ModuloMenu, Long> {

    @Query(value = """
            SELECT m.* FROM modulos_menu m
            JOIN rol_menus rm ON m.id = rm.menu_id
            WHERE rm.rol_id = :rolId AND m.estado = 'ACTIVO'
            ORDER BY m.orden ASC
            """, nativeQuery = true)
    List<ModuloMenu> findMenusByRolId(@Param("rolId") Long rolId);
}
