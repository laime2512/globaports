package com.globaports.backend.repository;

import com.globaports.backend.entity.OrdenProduccionEtapa;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface OrdenProduccionEtapaRepository extends JpaRepository<OrdenProduccionEtapa, Long> {

    boolean existsByPedidoId(String pedidoId);

    @EntityGraph(attributePaths = "operario")
    List<OrdenProduccionEtapa> findByPedidoIdOrderByIdAsc(String pedidoId);

    List<OrdenProduccionEtapa> findByPedidoIdIn(Collection<String> pedidoIds);
}
