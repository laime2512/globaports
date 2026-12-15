package com.globaports.backend.service;

import com.globaports.backend.domain.EstadoRegistro;
import com.globaports.backend.dto.ClienteDTO;
import com.globaports.backend.dto.ClienteRequest;
import com.globaports.backend.entity.Cliente;
import com.globaports.backend.exception.ConflictoException;
import com.globaports.backend.exception.RecursoNoEncontradoException;
import com.globaports.backend.mapper.DtoMapper;
import com.globaports.backend.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ClienteService {

    private final ClienteRepository repository;

    @Transactional(readOnly = true)
    public List<ClienteDTO> buscar(String q) {
        return repository.buscar(EstadoRegistro.ACTIVO, q == null ? "" : q.trim()).stream().map(DtoMapper::cliente).toList();
    }

    @Transactional(readOnly = true)
    public ClienteDTO obtener(Long id) {
        return DtoMapper.cliente(buscarPorId(id));
    }

    @Transactional
    public ClienteDTO crear(ClienteRequest req) {
        String ciNit = req.ciNit().trim();
        if (repository.existsByCiNit(ciNit)) {
            throw new ConflictoException("Ya existe un cliente con el CI/NIT " + ciNit);
        }
        Cliente c = new Cliente();
        aplicar(c, req);
        return DtoMapper.cliente(repository.save(c));
    }

    @Transactional
    public ClienteDTO actualizar(Long id, ClienteRequest req) {
        Cliente c = buscarPorId(id);
        String ciNit = req.ciNit().trim();
        if (repository.existsByCiNitAndIdNot(ciNit, id)) {
            throw new ConflictoException("Ya existe otro cliente con el CI/NIT " + ciNit);
        }
        aplicar(c, req);
        return DtoMapper.cliente(repository.save(c));
    }

    private Cliente buscarPorId(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Cliente no encontrado: " + id));
    }

    private void aplicar(Cliente c, ClienteRequest r) {
        c.setCiNit(r.ciNit().trim());
        c.setNombres(r.nombres().trim());
        c.setApellidoPaterno(r.apellidoPaterno());
        c.setApellidoMaterno(r.apellidoMaterno());
        c.setRazonSocial(r.razonSocial());
        c.setCelular(r.celular().trim());
        c.setTelefonoAlternativo(r.telefonoAlternativo());
        c.setEmail(r.email());
        c.setDireccionObra(r.direccionObra());
        c.setTipoCliente(r.tipoCliente() != null ? r.tipoCliente() : "Personal");
    }
}
