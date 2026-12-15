package com.globaports.backend.repository;

import com.globaports.backend.entity.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, String>, JpaSpecificationExecutor<Pedido> {

    /** Listado paginado: carga el vendedor con un JOIN (evita N+1). */
    @Override
    @EntityGraph(attributePaths = "vendedor")
    Page<Pedido> findAll(Specification<Pedido> spec, Pageable pageable);

    /** Detalle completo en una sola consulta. */
    @Query("select p from Pedido p where p.idPedido = :id")
    @EntityGraph(attributePaths = {"vendedor", "cliente", "detalles", "detalles.item", "detalles.item.categoria"})
    Optional<Pedido> findDetalleById(@Param("id") String id);

    /** SELECT ... FOR UPDATE: serializa pagos/cambios de estado concurrentes sobre el mismo pedido. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.idPedido = :id")
    Optional<Pedido> findByIdParaActualizar(@Param("id") String id);
}
