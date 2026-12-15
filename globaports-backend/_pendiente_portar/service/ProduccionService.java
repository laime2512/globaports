package com.globaports.backend.service;

import com.globaports.backend.domain.EstadoPedido;
import com.globaports.backend.domain.EtapaAccion;
import com.globaports.backend.domain.EtapaProduccion;
import com.globaports.backend.dto.ColaProduccionDto;
import com.globaports.backend.dto.EtapaDto;
import com.globaports.backend.dto.EtapaRequest;
import com.globaports.backend.dto.PedidoResumenDto;
import com.globaports.backend.entity.OrdenProduccionEtapa;
import com.globaports.backend.entity.Pedido;
import com.globaports.backend.exception.ApiException;
import com.globaports.backend.repository.OrdenProduccionEtapaRepository;
import com.globaports.backend.repository.PedidoRepository;
import com.globaports.backend.repository.UsuarioRepository;
import com.globaports.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProduccionService {

    private static final String PENDIENTE = "PENDIENTE";
    private static final String EN_CURSO = "EN_CURSO";
    private static final String COMPLETADA = "COMPLETADA";
    private static final String REPROCESO = "REPROCESO";

    private final PedidoRepository pedidoRepository;
    private final OrdenProduccionEtapaRepository etapaRepository;
    private final UsuarioRepository usuarioRepository;

    /** Cola del taller: ordenada por prioridad y fecha comprometida, con el avance de cada pedido. */
    @Transactional(readOnly = true)
    public List<ColaProduccionDto> cola() {
        List<Pedido> pedidos = pedidoRepository.findCola(
                List.of(EstadoPedido.EN_PRODUCCION.name(), EstadoPedido.CONTROL_CALIDAD.name()));
        if (pedidos.isEmpty()) {
            return List.of();
        }
        List<String> ids = pedidos.stream().map(Pedido::getIdPedido).toList();
        Map<String, List<OrdenProduccionEtapa>> porPedido = new HashMap<>();
        for (OrdenProduccionEtapa e : etapaRepository.findByPedidoIdIn(ids)) {
            porPedido.computeIfAbsent(e.getPedidoId(), k -> new ArrayList<>()).add(e);
        }

        List<ColaProduccionDto> resultado = new ArrayList<>();
        for (Pedido p : pedidos) {
            List<OrdenProduccionEtapa> etapas = porPedido.getOrDefault(p.getIdPedido(), List.of());
            int completadas = (int) etapas.stream().filter(e -> COMPLETADA.equals(e.getEstadoEtapa())).count();
            String actual = etapas.stream()
                    .filter(e -> EN_CURSO.equals(e.getEstadoEtapa()))
                    .map(OrdenProduccionEtapa::getEtapa)
                    .findFirst().orElse(null);
            resultado.add(new ColaProduccionDto(PedidoResumenDto.de(p), etapas.size(), completadas, actual));
        }
        return resultado;
    }

    @Transactional(readOnly = true)
    public List<EtapaDto> etapasDePedido(String pedidoId) {
        return etapaRepository.findByPedidoIdOrderByIdAsc(pedidoId).stream().map(EtapaDto::de).toList();
    }

    @Transactional
    public EtapaDto actualizarEtapa(Long etapaId, EtapaRequest req, AuthUser user) {
        OrdenProduccionEtapa etapa = etapaRepository.findById(etapaId)
                .orElseThrow(() -> ApiException.notFound("Etapa no encontrada"));
        Pedido pedido = pedidoRepository.findByIdForUpdate(etapa.getPedidoId())
                .orElseThrow(() -> ApiException.notFound("Pedido no encontrado"));

        EstadoPedido estadoPedido = EstadoPedido.valueOf(pedido.getEstadoActual());
        if (estadoPedido != EstadoPedido.EN_PRODUCCION && estadoPedido != EstadoPedido.CONTROL_CALIDAD) {
            throw ApiException.unprocessable("El pedido está en " + estadoPedido + ": no admite cambios de producción");
        }

        String actual = etapa.getEstadoEtapa();
        LocalDateTime ahora = LocalDateTime.now();
        EtapaAccion accion = req.accion();

        switch (accion) {
            case INICIAR -> {
                if (!PENDIENTE.equals(actual) && !REPROCESO.equals(actual)) {
                    throw ApiException.unprocessable("Solo se puede iniciar una etapa PENDIENTE o en REPROCESO (actual: " + actual + ")");
                }
                exigirEtapasPreviasCompletas(etapa);
                etapa.setEstadoEtapa(EN_CURSO);
                etapa.setFechaInicio(ahora);
                etapa.setFechaFin(null);
                if (req.operarioId() != null) {
                    etapa.setOperario(usuarioRepository.findById(req.operarioId())
                            .orElseThrow(() -> ApiException.notFound("Operario no encontrado")));
                } else if (etapa.getOperario() == null) {
                    etapa.setOperario(usuarioRepository.getReferenceById(user.id()));
                }
            }
            case COMPLETAR -> {
                if (!EN_CURSO.equals(actual)) {
                    throw ApiException.unprocessable("Solo se puede completar una etapa EN_CURSO (actual: " + actual + ")");
                }
                etapa.setEstadoEtapa(COMPLETADA);
                etapa.setFechaFin(ahora);
            }
            case REPROCESO -> {
                if (!COMPLETADA.equals(actual) && !EN_CURSO.equals(actual)) {
                    throw ApiException.unprocessable("Solo se puede reprocesar una etapa EN_CURSO o COMPLETADA (actual: " + actual + ")");
                }
                etapa.setEstadoEtapa(REPROCESO);
                etapa.setFechaFin(null);
            }
        }

        if (req.cantidadMerma() != null) {
            etapa.setCantidadMerma(etapa.getCantidadMerma() + req.cantidadMerma());
        }
        if (req.observaciones() != null && !req.observaciones().isBlank()) {
            etapa.setObservacionesPlanta(req.observaciones().trim());
        }
        etapaRepository.saveAndFlush(etapa);
        return EtapaDto.de(etapa);
    }

    /** La línea es secuencial: no se inicia una etapa si alguna anterior (que exista) no está completada. */
    private void exigirEtapasPreviasCompletas(OrdenProduccionEtapa etapa) {
        int orden = EtapaProduccion.valueOf(etapa.getEtapa()).ordinal();
        for (OrdenProduccionEtapa otra : etapaRepository.findByPedidoIdOrderByIdAsc(etapa.getPedidoId())) {
            int ordenOtra = EtapaProduccion.valueOf(otra.getEtapa()).ordinal();
            if (ordenOtra < orden && !COMPLETADA.equals(otra.getEstadoEtapa())) {
                throw ApiException.unprocessable("Primero debe completarse la etapa " + otra.getEtapa());
            }
        }
    }
}
