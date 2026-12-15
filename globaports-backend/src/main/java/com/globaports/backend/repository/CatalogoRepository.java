package com.globaports.backend.repository;

import com.globaports.backend.domain.EstadoRegistro;
import com.globaports.backend.entity.CatalogoItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CatalogoRepository extends JpaRepository<CatalogoItem, String> {

    @EntityGraph(attributePaths = "categoria")
    List<CatalogoItem> findByEstadoOrderByCodigoItem(EstadoRegistro estado);
}
