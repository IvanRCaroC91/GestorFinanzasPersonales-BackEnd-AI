package com.smartkash.finanzas.presupuestos.adaptadores.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Entidad JPA que representa la tabla de presupuestos.
 * Mapea los campos de persistencia y controla la concurrencia mediante bloqueo
 * optimista con {@code @Version}. Las reglas de negocio residen en {@code Presupuesto}.
 */
@Entity
@Table(name = "presupuestos")
class PresupuestoEntidad {

    @Id
    private UUID id;

    /** Identificador del propietario, emitido por el servicio de identidad. */
    @Column(name = "usuario_ref")
    private UUID usuarioRef;

    @Column(name = "categoria_id")
    private UUID categoriaId;

    /** Primer día del mes al que aplica el presupuesto. */
    @Column(name = "mes")
    private LocalDate mes;

    @Column(name = "limite")
    private BigDecimal limite;

    /** Control de concurrencia optimista; es {@code null} en filas nuevas. */
    @Version
    @Column(name = "version")
    private Long version;

    /** Constructor sin argumentos requerido por JPA. */
    protected PresupuestoEntidad() {
    }

    /**
     * Crea una fila con todos sus valores.
     *
     * @param version {@code null} para una fila nueva
     */
    PresupuestoEntidad(UUID id, UUID usuarioRef, UUID categoriaId, LocalDate mes,
                       BigDecimal limite, Long version) {
        this.id = id;
        this.usuarioRef = usuarioRef;
        this.categoriaId = categoriaId;
        this.mes = mes;
        this.limite = limite;
        this.version = version;
    }

    UUID id() {
        return id;
    }

    UUID usuarioRef() {
        return usuarioRef;
    }

    UUID categoriaId() {
        return categoriaId;
    }

    LocalDate mes() {
        return mes;
    }

    BigDecimal limite() {
        return limite;
    }

    Long version() {
        return version;
    }
}
