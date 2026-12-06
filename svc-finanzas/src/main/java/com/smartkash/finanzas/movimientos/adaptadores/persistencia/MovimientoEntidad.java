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
 *
 * <p>No se mapean {@code motivo_anulacion} ni {@code actualizado_en}: el MVP no anula ni
 * edita movimientos todavía, y la base de datos les da su valor por defecto.</p>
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

    /** Nombre del valor de {@code OrigenDeMovimiento}. */
    @Column(name = "origen")
    private String origen;

    @Column(name = "creado_en")
    private Instant creadoEn;

    /** Control de concurrencia optimista; es {@code null} en filas nuevas. */
    @Version
    @Column(name = "version")
    private Long version;

    /** Constructor sin argumentos requerido por JPA. */
    protected MovimientoEntidad() {
    }

    /** Crea una fila nueva con todos sus valores; la versión la asigna Hibernate. */
    MovimientoEntidad(UUID id, UUID usuarioRef, String tipo, UUID categoriaId, UUID comercioId,
                      BigDecimal importe, LocalDate fecha, String descripcion, String notas,
                      String estado, String origen, Instant creadoEn) {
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
        this.origen = origen;
        this.creadoEn = creadoEn;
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
