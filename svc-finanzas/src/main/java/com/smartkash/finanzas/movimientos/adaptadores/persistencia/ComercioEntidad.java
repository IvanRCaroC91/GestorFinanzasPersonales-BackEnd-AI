package com.smartkash.finanzas.movimientos.adaptadores.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.UUID;

/**
 * Entidad JPA de la tabla de comercios. La columna {@code creado_en} no se mapea: la rellena
 * la base de datos al insertar. Las reglas de negocio residen en {@code Comercio}.
 */
@Entity
@Table(name = "comercios")
class ComercioEntidad {

    @Id
    private UUID id;

    /** Identificador del propietario, emitido por el servicio de identidad. */
    @Column(name = "usuario_ref")
    private UUID usuarioRef;

    @Column(name = "nombre")
    private String nombre;

    /** Categoría de gasto por defecto. */
    @Column(name = "categoria_id")
    private UUID categoriaId;

    /** Control de concurrencia optimista; es {@code null} en filas nuevas. */
    @Version
    @Column(name = "version")
    private Long version;

    /** Constructor sin argumentos requerido por JPA. */
    protected ComercioEntidad() {
    }

    /**
     * Crea una fila con todos sus valores.
     *
     * @param version {@code null} para una fila nueva
     */
    ComercioEntidad(UUID id, UUID usuarioRef, String nombre, UUID categoriaId, Long version) {
        this.id = id;
        this.usuarioRef = usuarioRef;
        this.nombre = nombre;
        this.categoriaId = categoriaId;
        this.version = version;
    }

    UUID id() {
        return id;
    }

    UUID usuarioRef() {
        return usuarioRef;
    }

    String nombre() {
        return nombre;
    }

    UUID categoriaId() {
        return categoriaId;
    }

    Long version() {
        return version;
    }
}
