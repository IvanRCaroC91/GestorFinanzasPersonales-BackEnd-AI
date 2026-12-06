package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Entidad JPA de una línea de gasto. Guarda una copia del propietario para que los totales
 * por categoría filtren sin unir con la tabla de movimientos.
 */
@Entity
@Table(name = "lineas_movimiento")
class LineaMovimientoEntidad {

    @Id
    private UUID id;

    @Column(name = "usuario_ref")
    private UUID usuarioRef;

    @Column(name = "movimiento_id")
    private UUID movimientoId;

    /** Posición dentro del gasto; la columna es {@code smallint}. */
    @Column(name = "numero")
    private Short numero;

    @Column(name = "descripcion")
    private String descripcion;

    @Column(name = "cantidad")
    private BigDecimal cantidad;

    @Column(name = "valor_total")
    private BigDecimal valorTotal;

    @Column(name = "categoria_id")
    private UUID categoriaId;

    /** Constructor sin argumentos requerido por JPA. */
    protected LineaMovimientoEntidad() {
    }

    /** Crea una fila con todos sus valores. */
    LineaMovimientoEntidad(UUID id, UUID usuarioRef, UUID movimientoId, short numero, String descripcion,
                           BigDecimal cantidad, BigDecimal valorTotal, UUID categoriaId) {
        this.id = id;
        this.usuarioRef = usuarioRef;
        this.movimientoId = movimientoId;
        this.numero = numero;
        this.descripcion = descripcion;
        this.cantidad = cantidad;
        this.valorTotal = valorTotal;
        this.categoriaId = categoriaId;
    }

    UUID id() {
        return id;
    }

    UUID movimientoId() {
        return movimientoId;
    }

    short numero() {
        return numero;
    }

    String descripcion() {
        return descripcion;
    }

    BigDecimal cantidad() {
        return cantidad;
    }

    BigDecimal valorTotal() {
        return valorTotal;
    }

    UUID categoriaId() {
        return categoriaId;
    }
}
