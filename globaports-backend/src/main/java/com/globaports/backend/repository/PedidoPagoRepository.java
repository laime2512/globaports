package com.globaports.backend.repository;

import com.globaports.backend.entity.PedidoPago;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PedidoPagoRepository extends JpaRepository<PedidoPago, Long> {

    @EntityGraph(attributePaths = "usuarioCobro")
    List<PedidoPago> findByPedidoIdOrderByFechaPagoDescIdDesc(String pedidoId);
}
