package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Entidad JPA de la cabecera de un movimiento. Las líneas del gasto están en
 * {@link LineaMovimientoEntidad} y se enlazan por {@code movimiento_id}.
 */
@Entity
@Table(name = "movimientos")
class MovimientoEntidad {

    @Id
    private UUID id;

    /** Identificador del propietario, emitido por el servicio de identidad. */
    @Column(name = "usuario_ref")
    private UUID usuarioRef;

    /** Nombre del valor de {@code TipoDeMovimiento}. */
    @Column(name = "tipo")
    private String tipo;

    /** Categoría del ingreso; {@code null} en el gasto. */
    @Column(name = "categoria_id")
    private UUID categoriaId;

    /** Comercio del gasto; {@code null} en el ingreso. */
    @Column(name = "comercio_id")
    private UUID comercioId;

    @Column(name = "importe")
    private BigDecimal importe;

    @Column(name = "fecha")
    private LocalDate fecha;

    @Column(name = "descripcion")
    private String descripcion;

    @Column(name = "notas")
    private String notas;

    /** Nombre del valor de {@code EstadoDeMovimiento}. */
    @Column(name = "estado")
    private String estado;

    /** Motivo de la anulación; {@code null} si el movimiento no está anulado. */
    @Column(name = "motivo_anulacion")
    private String motivoAnulacion;

    /** Nombre del valor de {@code OrigenDeMovimiento}. */
    @Column(name = "origen")
    private String origen;

    @Column(name = "creado_en")
    private Instant creadoEn;

    /** Instante del último cambio; en una fila nueva coincide con el de registro. */
    @Column(name = "actualizado_en")
    private Instant actualizadoEn;

    /** Control de concurrencia optimista; es {@code null} en filas nuevas. */
    @Version
    @Column(name = "version")
    private Long version;

    /** Constructor sin argumentos requerido por JPA. */
    protected MovimientoEntidad() {
    }

    /**
     * Crea la fila con todos sus valores. Con {@code version} nula es una fila nueva y Hibernate
     * le asigna la versión; con versión, es el cambio de una fila existente y Hibernate comprueba
     * que siga teniendo esa versión al guardarla.
     */
    MovimientoEntidad(UUID id, UUID usuarioRef, String tipo, UUID categoriaId, UUID comercioId,
                      BigDecimal importe, LocalDate fecha, String descripcion, String notas,
                      String estado, String motivoAnulacion, String origen, Instant creadoEn,
                      Instant actualizadoEn, Long version) {
        this.id = id;
        this.usuarioRef = usuarioRef;
        this.tipo = tipo;
        this.categoriaId = categoriaId;
        this.comercioId = comercioId;
        this.importe = importe;
        this.fecha = fecha;
        this.descripcion = descripcion;
        this.notas = notas;
        this.estado = estado;
        this.motivoAnulacion = motivoAnulacion;
        this.origen = origen;
        this.creadoEn = creadoEn;
        this.actualizadoEn = actualizadoEn;
        this.version = version;
    }

    UUID id() {
        return id;
    }

    String tipo() {
        return tipo;
    }

    UUID categoriaId() {
        return categoriaId;
    }

    UUID comercioId() {
        return comercioId;
    }

    BigDecimal importe() {
        return importe;
    }

    LocalDate fecha() {
        return fecha;
    }

    String descripcion() {
        return descripcion;
    }

    String notas() {
        return notas;
    }

    String estado() {
        return estado;
    }

    String motivoAnulacion() {
        return motivoAnulacion;
    }

    String origen() {
        return origen;
    }

    Instant creadoEn() {
        return creadoEn;
    }

    Long version() {
        return version;
    }
}
