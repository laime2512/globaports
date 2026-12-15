package com.globaports.backend.repository;

import com.globaports.backend.domain.EstadoRegistro;
import com.globaports.backend.entity.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    boolean existsByCiNit(String ciNit);

    boolean existsByCiNitAndIdNot(String ciNit, Long id);

    @Query("""
        select c from Cliente c
        where c.estado = :estado
          and (lower(c.nombres) like lower(concat('%', :q, '%'))
            or lower(coalesce(c.apellidoPaterno, '')) like lower(concat('%', :q, '%'))
            or lower(coalesce(c.razonSocial, '')) like lower(concat('%', :q, '%'))
            or c.ciNit like concat('%', :q, '%')
            or c.celular like concat('%', :q, '%'))
        order by c.nombres, c.apellidoPaterno
        """)
    List<Cliente> buscar(@Param("estado") EstadoRegistro estado, @Param("q") String q);
}
