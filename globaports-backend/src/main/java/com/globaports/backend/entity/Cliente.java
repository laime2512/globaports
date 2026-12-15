package com.globaports.backend.entity;

import com.globaports.backend.domain.EstadoRegistro;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor
@Entity
@Table(name = "clientes")
public class Cliente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ci_nit", nullable = false, unique = true, length = 30)
    private String ciNit;

    @Column(nullable = false, length = 120)
    private String nombres;

    @Column(name = "apellido_paterno", length = 100)
    private String apellidoPaterno;

    @Column(name = "apellido_materno", length = 100)
    private String apellidoMaterno;

    @Column(name = "razon_social", length = 200)
    private String razonSocial;

    @Column(nullable = false, length = 30)
    private String celular;

    @Column(name = "telefono_alternativo", length = 30)
    private String telefonoAlternativo;

    @Column(length = 150)
    private String email;

    @Column(name = "direccion_obra")
    private String direccionObra;

    /** Personal | Empresa | Constructora (valores tal cual los exige el CHECK de la BD). */
    @Column(name = "tipo_cliente", nullable = false, length = 20)
    private String tipoCliente = "Personal";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoRegistro estado = EstadoRegistro.ACTIVO;

    @Column(name = "fecha_registro", nullable = false, insertable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    /** Nombre para mostrar / snapshot en pedidos. */
    public String nombreParaDocumento() {
        if (razonSocial != null && !razonSocial.isBlank()) {
            return razonSocial;
        }
        StringBuilder sb = new StringBuilder(nombres);
        if (apellidoPaterno != null && !apellidoPaterno.isBlank()) sb.append(' ').append(apellidoPaterno);
        if (apellidoMaterno != null && !apellidoMaterno.isBlank()) sb.append(' ').append(apellidoMaterno);
        return sb.toString().trim();
    }
}
