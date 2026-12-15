package com.globaports.backend.repository;

import com.globaports.backend.entity.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    List<Categoria> findByEstadoOrderByNombreAsc(String estado);
}
