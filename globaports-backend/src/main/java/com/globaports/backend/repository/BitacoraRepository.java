package com.globaports.backend.repository;

import com.globaports.backend.entity.Bitacora;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BitacoraRepository extends JpaRepository<Bitacora, Long> {

    @EntityGraph(attributePaths = "usuario")
    List<Bitacora> findByPedidoIdOrderByFechaHoraDescIdDesc(String pedidoId);
}
