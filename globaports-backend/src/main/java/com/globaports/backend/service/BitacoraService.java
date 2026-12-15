package com.globaports.backend.service;

import com.globaports.backend.domain.EstadoPedido;
import com.globaports.backend.entity.Bitacora;
import com.globaports.backend.repository.BitacoraRepository;
import com.globaports.backend.repository.UsuarioRepository;
import com.globaports.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BitacoraService {

    private final BitacoraRepository bitacoraRepository;
    private final UsuarioRepository usuarioRepository;
    private final CorrelativoService correlativoService;

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(String pedidoId, EstadoPedido anterior, EstadoPedido nuevo, AuthUser user, String observaciones) {
        Bitacora b = new Bitacora();
        b.setCodigoBitacora(correlativoService.siguiente("BIT"));
        b.setPedidoId(pedidoId);
        b.setEstadoAnterior(anterior);
        b.setEstadoNuevo(nuevo);
        b.setUsuario(usuarioRepository.getReferenceById(user.userId()));
        b.setRolEjecutor(user.rol());
        b.setObservaciones(observaciones);
        bitacoraRepository.save(b);
    }
}
