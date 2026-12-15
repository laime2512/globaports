package com.globaports.backend.repository;

import com.globaports.backend.entity.UsuarioCredencial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsuarioCredencialRepository extends JpaRepository<UsuarioCredencial, Long> {
    Optional<UsuarioCredencial> findByUsername(String username);
}
