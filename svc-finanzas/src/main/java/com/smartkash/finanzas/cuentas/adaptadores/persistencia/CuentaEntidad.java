package com.smartkash.finanzas.cuentas.adaptadores.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CurrentTimestamp;
import org.hibernate.annotations.SourceType;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Fila de la tabla de cuentas vista desde el código.
 *
 * <p>Qué es: una entidad, una clase que JPA sabe relacionar con una tabla.
 * Cada objeto es una fila y cada campo una columna. No es la clase de negocio {@code Cuenta}: aquella contiene las
 * reglas y no sabe nada de la base de datos; esta solo describe cómo está guardada.</p>
 *
 * <p>Sin métodos que cambien valores: una fila, una vez creada o leída, no puede modificarse
 * por accidente. El tipo se guarda como texto, tal como está en la tabla; quien lo convierte
 * al tipo del negocio es el adaptador del repositorio.</p>
 *
 * <p>Fechas de control: {@code creado_en} no se mapea; la rellena la base de datos con su valor
 * por defecto al insertar. {@code actualizado_en} sí se mapea, para renovarla en cada cambio: al
 * insertar no se envía ({@code insertable = false}) y vale el {@code now()} por defecto de la
 * tabla; en cada {@code UPDATE}, {@code @CurrentTimestamp} hace que Hibernate escriba
 * {@code current_timestamp} en la propia sentencia. Con {@code SourceType.DB} la hora la pone la
 * base de datos, igual que al insertar, y no el reloj de la máquina donde corre el servicio.</p>
 *
 * <p>Versión y bloqueo optimista: el campo {@code version} lleva {@code @Version}. Con esa
 * anotación, Hibernate añade la versión a cada {@code UPDATE} ({@code ... WHERE id = ? AND
 * version = ?}) y la sube en uno. Si otra operación cambió la fila antes, no se actualiza
 * ninguna y Hibernate lanza un error de bloqueo optimista en lugar de pisar el cambio ajeno.
 * Se llama "optimista" porque no bloquea la fila mientras se edita: confía en que los choques
 * son raros y solo los detecta al guardar.</p>
 *
 * <p>Por qué {@code Long} y no {@code long}: una fila nueva lleva la versión a {@code null}.
 * Así Spring Data sabe que es nueva y la inserta directamente (Hibernate le pone la versión 0);
 * con un primitivo no podría distinguirla de una existente.</p>
 *
 * <p>Regla: al arrancar, se comprueba que estas columnas existen en la tabla que creó la
 * migración; si no existen, el servicio no arranca.</p>
 */

@Entity
@Table (name = "cuentas")
class CuentaEntidad {
    @Id
    private UUID id;

    @Column(name = "usuario_ref")
    private UUID usuarioRef;

    @Column(name = "tipo")
    private String tipo;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "saldo_inicial")
    private BigDecimal saldoInicial;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "predeterminada")
    private boolean predeterminada;

    @Column(name = "archivada")
    private boolean archivada;

    @Version
    @Column(name = "version")
    private Long version;

    @CurrentTimestamp(event = EventType.UPDATE, source = SourceType.DB)
    @Column(name = "actualizado_en", insertable = false)
    private OffsetDateTime actualizadoEn;

    /** JPA exige un constructor sin parámetros para poder crear el objeto al leer una fila. */
    protected CuentaEntidad() {
    }

    /**
     * Crea una fila nueva con todos sus datos.
     *
     * <p>Es del paquete (sin {@code public}) porque solo {@link RepositorioCuentasJpa}, que está
     * en esta misma carpeta, debe poder crear filas.</p>
     *
     * @param id             identificador de la cuenta
     * @param usuarioRef     dueño de la cuenta
     * @param tipo           tipo, como texto
     * @param nombre         nombre visible
     * @param saldoInicial   saldo en la fecha de inicio
     * @param fechaInicio    fecha desde la que se calcula el saldo
     * @param predeterminada si es la cuenta predeterminada
     * @param archivada      si está archivada
     * @param version        versión leída; {@code null} si la fila es nueva
     */
    CuentaEntidad(UUID id, UUID usuarioRef, String tipo, String nombre, BigDecimal saldoInicial,
                  LocalDate fechaInicio, boolean predeterminada, boolean archivada, Long version) {
        this.id = id;
        this.usuarioRef = usuarioRef;
        this.tipo = tipo;
        this.nombre = nombre;
        this.saldoInicial = saldoInicial;
        this.fechaInicio = fechaInicio;
        this.predeterminada = predeterminada;
        this.archivada = archivada;
        this.version = version;
    }

    /** @return identificador de la cuenta */
    UUID id() {
        return id;
    }

    /** @return dueño de la cuenta */
    UUID usuarioRef() {
        return usuarioRef;
    }

    /** @return tipo, como texto */
    String tipo() {
        return tipo;
    }

    /** @return nombre visible */
    String nombre() {
        return nombre;
    }

    /** @return saldo en la fecha de inicio */
    BigDecimal saldoInicial() {
        return saldoInicial;
    }

    /** @return fecha desde la que se calcula el saldo */
    LocalDate fechaInicio() {
        return fechaInicio;
    }

    /** @return si es la cuenta predeterminada */
    boolean predeterminada() {
        return predeterminada;
    }

    /** @return si está archivada */
    boolean archivada() {
        return archivada;
    }

    /** @return versión de la fila; la sube Hibernate en cada cambio guardado */
    Long version() {
        return version;
    }
}


