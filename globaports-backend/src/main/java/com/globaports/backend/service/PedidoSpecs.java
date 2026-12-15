package com.globaports.backend.service;

import com.globaports.backend.domain.EstadoPedido;
import com.globaports.backend.domain.TipoDocumento;
import com.globaports.backend.entity.Pedido;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class PedidoSpecs {

    private PedidoSpecs() {
    }

    public static Specification<Pedido> filtrar(Long soloVendedorId, EstadoPedido estado, TipoDocumento tipo, String q) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (soloVendedorId != null) ps.add(cb.equal(root.get("vendedor").get("id"), soloVendedorId));
            if (estado != null) ps.add(cb.equal(root.get("estadoActual"), estado));
            if (tipo != null) ps.add(cb.equal(root.get("tipoDocumento"), tipo));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                ps.add(cb.or(
                        cb.like(cb.lower(root.get("idPedido")), like),
                        cb.like(cb.lower(root.get("nombreClienteSnapshot")), like),
                        cb.like(cb.lower(root.get("ciNitSnapshot")), like)));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }
}
