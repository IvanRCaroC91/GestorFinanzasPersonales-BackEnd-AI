package com.smartkash.finanzas.movimientos.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Ingreso o gasto de la persona.
 *
 * <p>El ingreso lleva importe y categoría, sin comercio ni líneas. El gasto lleva comercio y
 * entre 1 y 100 líneas, cada una con su categoría; su importe es la suma de las líneas.</p>
 *
 * <p>Es inmutable: editar o anular devuelve una copia con la misma identidad, el mismo instante
 * de registro y la misma versión, que el repositorio incrementa al guardar. Un movimiento
 * anulado conserva sus datos y su motivo, pero ya no admite cambios.</p>
 *
 * @param categoriaId categoría del ingreso; {@code null} en el gasto
 * @param comercioId  comercio del gasto; {@code null} en el ingreso
 * @param comercio    nombre del comercio del gasto; {@code null} en el ingreso
 * @param notas       notas libres o {@code null}
 * @param motivoAnulacion motivo de la anulación; solo y siempre en los anulados
 * @param creadoEn    instante del registro
 * @param version     contador de cambios para el control de concurrencia optimista
 */
public record Movimiento(UUID id, TipoDeMovimiento tipo, BigDecimal importe, LocalDate fecha,
                         UUID categoriaId, UUID comercioId, String comercio, String descripcion,
                         String notas, EstadoDeMovimiento estado, String motivoAnulacion,
                         OrigenDeMovimiento origen,
                         List<LineaDeGasto> lineas, Instant creadoEn, long version) {

    /** Zona horaria en la que se calculan la fecha contable y los meses. */
    public static final ZoneId ZONA_CONTABLE = ZoneId.of("America/Bogota");

    public static final int LARGO_MAXIMO_DE_LA_DESCRIPCION = 140;
    public static final int LARGO_MAXIMO_DE_LAS_NOTAS = 500;
    public static final int MAXIMO_DE_LINEAS = 100;
    public static final int LARGO_MAXIMO_DEL_MOTIVO = 200;

    /** Forma y tope de un importe: hasta 12 dígitos enteros y 2 decimales. */
    public static final int DIGITOS_ENTEROS_DEL_IMPORTE = 12;
    public static final int DECIMALES_DEL_IMPORTE = Importes.DECIMALES_DEL_DINERO;
    public static final BigDecimal IMPORTE_MAXIMO = Importes.MAXIMO;

    public Movimiento {
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(tipo, "El tipo es obligatorio");
        Objects.requireNonNull(fecha, "La fecha es obligatoria");
        Objects.requireNonNull(estado, "El estado es obligatorio");
        Objects.requireNonNull(origen, "El origen es obligatorio");
        Objects.requireNonNull(creadoEn, "La fecha de registro es obligatoria");
        importe = Importes.dinero(importe, "El importe");
        descripcion = Importes.texto(descripcion, LARGO_MAXIMO_DE_LA_DESCRIPCION, "La descripción");
        notas = limpiarNotas(notas);
        motivoAnulacion = motivoAnulacion == null ? null
                : Importes.texto(motivoAnulacion, LARGO_MAXIMO_DEL_MOTIVO, "El motivo de la anulación");
        if ((estado == EstadoDeMovimiento.ANULADO) != (motivoAnulacion != null)) {
            throw new IllegalArgumentException("Solo un movimiento anulado lleva motivo de anulación, y siempre");
        }
        lineas = lineas == null ? List.of() : List.copyOf(lineas);
        if (version < 0) {
            throw new IllegalArgumentException("La versión no puede ser negativa");
        }
        if (tipo == TipoDeMovimiento.INGRESO) {
            validarIngreso(categoriaId, comercioId, comercio, lineas);
        } else {
            validarGasto(importe, categoriaId, comercioId, lineas);
        }
    }

    /** Crea un ingreso manual y efectivo. */
    public static Movimiento ingreso(UUID id, BigDecimal importe, LocalDate fecha, UUID categoriaId,
                                     String descripcion, String notas, Instant creadoEn) {
        return new Movimiento(id, TipoDeMovimiento.INGRESO, importe, fecha, categoriaId, null, null,
                descripcion, notas, EstadoDeMovimiento.EFECTIVO, null, OrigenDeMovimiento.MANUAL, List.of(),
                creadoEn, 0L);
    }

    /**
     * Crea un gasto manual y efectivo en un comercio. El importe es la suma de las líneas y, si
     * no hay descripción, se usa el nombre del comercio.
     */
    public static Movimiento gasto(UUID id, LocalDate fecha, Comercio comercio, String descripcion,
                                   String notas, List<LineaDeGasto> lineas, Instant creadoEn) {
        Objects.requireNonNull(comercio, "El comercio es obligatorio");
        Objects.requireNonNull(lineas, "Las líneas son obligatorias");
        String texto = descripcion == null || descripcion.isBlank() ? comercio.nombre() : descripcion;
        return new Movimiento(id, TipoDeMovimiento.GASTO, sumar(lineas), fecha, null, comercio.id(),
                comercio.nombre(), texto, notas, EstadoDeMovimiento.EFECTIVO, null, OrigenDeMovimiento.MANUAL,
                lineas, creadoEn, 0L);
    }

    /**
     * Devuelve el ingreso con los datos nuevos. Todos los valores son los definitivos: quien
     * edita completa los que no cambian con los actuales.
     *
     * @throws ConflictoDeMovimiento    si el movimiento está anulado
     * @throws IllegalStateException    si el movimiento no es un ingreso
     * @throws IllegalArgumentException si algún dato incumple las reglas del ingreso
     */
    public Movimiento conDatosDeIngreso(BigDecimal importe, LocalDate fecha, UUID categoriaId,
                                        String descripcion, String notas) {
        exigirEditable(TipoDeMovimiento.INGRESO);
        return new Movimiento(id, tipo, importe, fecha, categoriaId, null, null, descripcion, notas,
                estado, null, origen, List.of(), creadoEn, version);
    }

    /**
     * Devuelve el gasto con los datos nuevos; el importe vuelve a ser la suma de las líneas.
     *
     * @throws ConflictoDeMovimiento    si el movimiento está anulado
     * @throws IllegalStateException    si el movimiento no es un gasto
     * @throws IllegalArgumentException si algún dato incumple las reglas del gasto
     */
    public Movimiento conDatosDeGasto(LocalDate fecha, Comercio comercio, String descripcion, String notas,
                                      List<LineaDeGasto> lineas) {
        exigirEditable(TipoDeMovimiento.GASTO);
        Objects.requireNonNull(comercio, "El comercio es obligatorio");
        Objects.requireNonNull(lineas, "Las líneas son obligatorias");
        return new Movimiento(id, tipo, sumar(lineas), fecha, null, comercio.id(), comercio.nombre(),
                descripcion, notas, estado, null, origen, lineas, creadoEn, version);
    }

    /**
     * Devuelve el movimiento anulado con su motivo. Deja de contar en los totales, pero conserva
     * todos sus datos para el historial.
     *
     * @throws ConflictoDeMovimiento    si ya estaba anulado
     * @throws IllegalArgumentException si el motivo está vacío o supera los 200 caracteres
     */
    public Movimiento anulado(String motivo) {
        Objects.requireNonNull(motivo, "El motivo de la anulación es obligatorio");
        if (estado == EstadoDeMovimiento.ANULADO) {
            throw ConflictoDeMovimiento.yaAnulado();
        }
        return new Movimiento(id, tipo, importe, fecha, categoriaId, comercioId, comercio, descripcion, notas,
                EstadoDeMovimiento.ANULADO, motivo, origen, lineas, creadoEn, version);
    }

    private void exigirEditable(TipoDeMovimiento esperado) {
        if (estado == EstadoDeMovimiento.ANULADO) {
            throw ConflictoDeMovimiento.anulado();
        }
        if (tipo != esperado) {
            throw new IllegalStateException("El movimiento no es de tipo " + esperado);
        }
    }

    private static void validarIngreso(UUID categoriaId, UUID comercioId, String comercio, List<LineaDeGasto> lineas) {
        Objects.requireNonNull(categoriaId, "La categoría del ingreso es obligatoria");
        if (comercioId != null || comercio != null || !lineas.isEmpty()) {
            throw new IllegalArgumentException("Un ingreso no lleva comercio ni líneas");
        }
    }

    private static void validarGasto(BigDecimal importe, UUID categoriaId, UUID comercioId, List<LineaDeGasto> lineas) {
        Objects.requireNonNull(comercioId, "El comercio del gasto es obligatorio");
        if (categoriaId != null) {
            throw new IllegalArgumentException("En un gasto la categoría va en cada línea");
        }
        if (lineas.isEmpty() || lineas.size() > MAXIMO_DE_LINEAS) {
            throw new IllegalArgumentException("Un gasto lleva entre 1 y " + MAXIMO_DE_LINEAS + " líneas");
        }
        for (int i = 0; i < lineas.size(); i++) {
            if (lineas.get(i).numero() != i + 1) {
                throw new IllegalArgumentException("Las líneas se numeran de forma consecutiva desde 1");
            }
        }
        if (importe.compareTo(sumar(lineas)) != 0) {
            throw new IllegalArgumentException("El importe del gasto debe ser la suma de sus líneas");
        }
    }

    private static BigDecimal sumar(List<LineaDeGasto> lineas) {
        return lineas.stream().map(LineaDeGasto::valorTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String limpiarNotas(String notas) {
        if (notas == null || notas.isBlank()) {
            return null;
        }
        String limpias = notas.strip();
        if (limpias.length() > LARGO_MAXIMO_DE_LAS_NOTAS) {
            throw new IllegalArgumentException(
                    "Las notas admiten como máximo " + LARGO_MAXIMO_DE_LAS_NOTAS + " caracteres");
        }
        return limpias;
    }
}
