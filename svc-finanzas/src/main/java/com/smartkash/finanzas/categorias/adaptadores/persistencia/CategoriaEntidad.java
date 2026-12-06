package com.smartkash.finanzas.categorias.adaptadores.persistencia;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * Entidad JPA que representa la tabla de categorías.
 * Mapea los campos de persistencia y controla la concurrencia mediante bloqueo
 * optimista con {@code @Version}. Las reglas de negocio residen en {@code Categoria}.
 */

@Entity
@Table(name="categorias")
public class CategoriaEntidad {

    @Id
    private UUID id;

    /** Identificador del propietario, emitido por el servicio de identidad. */
    @Column(name = "usuario_ref")
    private UUID usuarioRef;

    /** Nombre del valor de {@code TipoDeCategoria}. */
    @Column(name="tipo")
    private String tipo;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "color")
    private String color;

    @Column(name = "icono")
    private String icono;

    /** Control de concurrencia optimista; es {@code null} en filas nuevas. */
    @Version
    @Column(name = "version")
    private Long version;

    /** Constructor sin argumentos requerido por JPA. */
    protected CategoriaEntidad() {}

    /**
     * Crea una fila con todos sus valores.
     *
     * @param version {@code null} para una fila nueva
     */
    CategoriaEntidad(UUID id, UUID usuarioRef, String tipo, String nombre, String color, String icono,
                     Long version) {
        this.id = id;
        this.usuarioRef = usuarioRef;
        this.tipo = tipo;
        this.nombre = nombre;
        this.color = color;
        this.icono = icono;
        this.version = version;
    }

    UUID id(){
        return id;
    }

    UUID usuarioRef(){
        return usuarioRef;
    }

    String tipo(){
        return tipo;
    }

    String nombre(){
        return nombre;
    }

    String color() {
        return color;
    }

    String icono() {
        return icono;
    }

    Long version(){
        return version;
    }
}
