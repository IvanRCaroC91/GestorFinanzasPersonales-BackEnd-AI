package com.smartkash.finanzas.cuentas.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Cuenta financiera de una persona: el lugar donde está su dinero.
 *
 * <p>Qué es un {@code record}: una clase para datos que no cambian. Java crea solo el
 * constructor, los accesos y la comparación. El bloque del constructor compacto valida los
 * datos, así que no puede existir una cuenta con un nombre vacío.</p>
 *
 * <p>Reglas:</p>
 * <ul>
 *   <li>El nombre se guarda sin espacios al inicio ni al final y tiene entre 1 y
 *       {@value #LARGO_MAXIMO_DEL_NOMBRE} caracteres.</li>
 *   <li>El saldo inicial puede ser negativo, porque una cuenta corriente puede estar en
 *       descubierto. Admite como máximo {@value #DECIMALES_DEL_SALDO} decimales y
 *       {@value #DIGITOS_ENTEROS_DEL_SALDO} dígitos enteros, y siempre se guarda con
 *       exactamente dos decimales: así la cuenta es idéntica antes y después de pasar por la
 *       base de datos, que también guarda dos.</li>
 *   <li>El importe es un {@link BigDecimal}, nunca un {@code double}: los decimales binarios no
 *       representan bien los céntimos. Nunca se redondea: si trae más decimales de los
 *       permitidos, la cuenta se rechaza.</li>
 *   <li>La versión cuenta los cambios guardados de la cuenta y nunca es negativa. La sube la
 *       base de datos al guardar cada cambio; el dominio solo la transporta. Sirve para
 *       detectar que dos personas (o dos pestañas) intentan cambiar la misma cuenta a la vez.</li>
 * </ul>
 *
 * <p>Comportamiento: {@link #renombrar}, {@link #archivar} y {@link #reactivar} no cambian la
 * cuenta, devuelven otra nueva con el cambio aplicado.</p>
 *
 * <p>Esta clase no sabe nada de la base de datos ni de la web.</p>
 *
 * @param id             identificador de la cuenta
 * @param tipo           clase de cuenta; viene de la enumeración {@link TipoDeCuenta}
 * @param nombre         nombre visible
 * @param saldoInicial   saldo en la fecha de inicio, con dos decimales
 * @param fechaInicio    fecha desde la que se calcula el saldo
 * @param predeterminada si es la cuenta sugerida por defecto
 * @param archivada      si está oculta para registros nuevos
 * @param version        cantidad de cambios guardados; la usa el bloqueo optimista
 */
public record Cuenta(
        UUID id,
        TipoDeCuenta tipo,
        String nombre,
        BigDecimal saldoInicial,
        LocalDate fechaInicio,
        boolean predeterminada,
        boolean archivada,
        long version) {

    /** Mayor largo admitido para el nombre; coincide con la columna de la tabla. */
    public static final int LARGO_MAXIMO_DEL_NOMBRE = 60;

    /** Decimales exactos del saldo; coincide con la columna de la tabla. */
    public static final int DECIMALES_DEL_SALDO = 2;

    /** Mayor cantidad de dígitos antes de la coma que admite el saldo. */
    public static final int DIGITOS_ENTEROS_DEL_SALDO = 12;

    /**
     * Valida los datos al crear la cuenta y deja el nombre y el saldo en su forma final.
     *
     * @throws NullPointerException     si falta algún dato obligatorio
     * @throws IllegalArgumentException si el nombre queda vacío o supera el largo máximo, o si
     *                                  el saldo tiene demasiados decimales o demasiados enteros, o si
     *                                  la versión es negativa
     */
    public Cuenta {
        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(tipo, "El tipo de cuenta es obligatorio");
        Objects.requireNonNull(nombre, "El nombre es obligatorio");
        Objects.requireNonNull(saldoInicial, "El saldo inicial es obligatorio");
        Objects.requireNonNull(fechaInicio, "La fecha de inicio es obligatoria");

        nombre = nombre.strip();
        if (nombre.isEmpty() || nombre.length() > LARGO_MAXIMO_DEL_NOMBRE) {
            throw new IllegalArgumentException(
                    "El nombre debe tener entre 1 y " + LARGO_MAXIMO_DEL_NOMBRE + " caracteres");
        }

        saldoInicial = normalizarSaldo(saldoInicial);

        if (version < 0) {
            throw new IllegalArgumentException("La versión no puede ser negativa");
        }
    }

    /**
     * Devuelve una copia de la cuenta con otro nombre.
     *
     * <p>Por qué devuelve una cuenta nueva: un {@code record} no se puede modificar. Quien tenga
     * la cuenta anterior la sigue viendo igual, y no existe ningún momento en que la cuenta esté
     * a medio cambiar. La copia pasa por el mismo constructor, así que el nombre nuevo cumple
     * exactamente las mismas reglas que al crear la cuenta (sin espacios sobrantes, entre 1 y
     * {@value #LARGO_MAXIMO_DEL_NOMBRE} caracteres).</p>
     *
     * <p>Qué no comprueba: si la persona ya tiene otra cuenta con ese nombre. Eso exige mirar
     * sus demás cuentas, y lo hace el caso de uso.</p>
     *
     * @param nuevoNombre el nombre que tendrá la copia
     * @return la cuenta con el nombre nuevo y todo lo demás igual, versión incluida
     * @throws NullPointerException     si el nombre es nulo
     * @throws IllegalArgumentException si el nombre queda vacío o supera el largo máximo
     */
    public Cuenta renombrar(String nuevoNombre) {
        return new Cuenta(id, tipo, nuevoNombre, saldoInicial, fechaInicio, predeterminada, archivada, version);
    }

    /**
     * Devuelve una copia de la cuenta marcada como archivada: deja de ofrecerse para registros
     * nuevos, pero no se borra.
     *
     * @return la cuenta archivada, con todo lo demás igual
     */
    public Cuenta archivar() {
        return conArchivada(true);
    }

    /**
     * Devuelve una copia de la cuenta sin la marca de archivada: vuelve a ofrecerse para
     * registros nuevos.
     *
     * @return la cuenta activa, con todo lo demás igual
     */
    public Cuenta reactivar() {
        return conArchivada(false);
    }

    /** Copia la cuenta cambiando solo la marca de archivada. */
    private Cuenta conArchivada(boolean archivadaNueva) {
        return new Cuenta(id, tipo, nombre, saldoInicial, fechaInicio, predeterminada, archivadaNueva, version);
    }

    /**
     * Comprueba el saldo y lo devuelve con exactamente dos decimales.
     *
     * <p>Se usa {@link RoundingMode#UNNECESSARY}: si ajustar a dos decimales obligara a perder
     * dígitos (por ejemplo 1,505), lanza error en lugar de redondear. Un cero de más (1,500)
     * sí se admite, porque no pierde nada.</p>
     *
     * <p>Cómo se cuentan los enteros: {@code precision} es el total de dígitos y {@code scale}
     * los que van después de la coma; la diferencia son los de antes.</p>
     */
    private static BigDecimal normalizarSaldo(BigDecimal saldo) {
        BigDecimal conDecimales;
        try {
            conDecimales = saldo.setScale(DECIMALES_DEL_SALDO, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException(
                    "El saldo inicial admite como máximo " + DECIMALES_DEL_SALDO + " decimales");
        }
        if (conDecimales.precision() - conDecimales.scale() > DIGITOS_ENTEROS_DEL_SALDO) {
            throw new IllegalArgumentException(
                    "El saldo inicial admite como máximo " + DIGITOS_ENTEROS_DEL_SALDO + " dígitos enteros");
        }
        return conDecimales;
    }
}
