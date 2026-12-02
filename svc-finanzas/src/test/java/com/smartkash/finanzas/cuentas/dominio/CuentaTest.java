package com.smartkash.finanzas.cuentas.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Pruebas de {@link Cuenta}.
 *
 * <p>Qué comprueban: que no puede existir una cuenta con datos inválidos. El constructor
 * compacto del {@code record} es la única puerta de entrada, así que basta con intentar crear
 * cuentas con datos buenos y malos y ver qué pasa.</p>
 *
 * <p>También comprueban el comportamiento de la cuenta (renombrar, archivar, reactivar): cada
 * cambio devuelve una cuenta nueva, pasa por las mismas reglas que al crearla y deja la
 * original sin tocar.</p>
 *
 * <p>Qué es {@code @CsvSource}: da a una prueba parametrizada varias filas de valores separados
 * por comas; cada fila es una ejecución.</p>
 *
 * <p>Son pruebas de dominio: no arrancan Spring ni tocan la base de datos, por eso tardan
 * milisegundos.</p>
 */
class CuentaTest {

    private static final UUID ID = UUID.randomUUID();
    private static final LocalDate FECHA = LocalDate.of(2026, 1, 1);

    /**
     * Los espacios que la persona deja sin querer al principio o al final no forman parte del
     * nombre. Si se guardaran, "Nómina" y "Nómina " parecerían dos cuentas distintas.
     */
    @Test
    void el_nombre_pierde_los_espacios_del_inicio_y_del_final() {
        Cuenta cuenta = cuentaConNombre("   Nómina  ");

        assertThat(cuenta.nombre()).isEqualTo("Nómina");
    }

    /**
     * Un nombre vacío o hecho solo de espacios, tabuladores o saltos de línea no sirve para
     * reconocer la cuenta. Se comprueba después de quitar los espacios, por eso "   " también
     * se rechaza.
     *
     * @param nombre nombre sin ningún carácter visible
     */
    @ParameterizedTest(name = "rechaza [{0}]")
    @ValueSource(strings = {"", "   ", "\t", " \n "})
    void rechaza_un_nombre_vacio_o_en_blanco(String nombre) {
        assertThatIllegalArgumentException().isThrownBy(() -> cuentaConNombre(nombre));
    }

    /** El límite está incluido: un nombre de exactamente 60 caracteres es válido. */
    @Test
    void acepta_un_nombre_de_60_caracteres() {
        String nombre = "a".repeat(Cuenta.LARGO_MAXIMO_DEL_NOMBRE);

        assertThat(cuentaConNombre(nombre).nombre()).hasSize(60);
    }

    /**
     * Un carácter más que el límite se rechaza. Coincide con la columna de la tabla, que admite
     * como mucho 60: así el error llega claro desde el dominio y no como un fallo de la base.
     */
    @Test
    void rechaza_un_nombre_de_61_caracteres() {
        String nombre = "a".repeat(Cuenta.LARGO_MAXIMO_DEL_NOMBRE + 1);

        assertThatIllegalArgumentException().isThrownBy(() -> cuentaConNombre(nombre));
    }

    /**
     * El largo se mide después de quitar los espacios de los extremos: 60 caracteres rodeados de
     * espacios siguen siendo un nombre válido de 60.
     */
    @Test
    void mide_el_largo_despues_de_quitar_los_espacios() {
        String nombre = "  " + "a".repeat(Cuenta.LARGO_MAXIMO_DEL_NOMBRE) + "  ";

        assertThat(cuentaConNombre(nombre).nombre()).hasSize(60);
    }

    // ---------- Saldo inicial ----------

    /**
     * Una cuenta corriente puede empezar en descubierto, así que el saldo inicial negativo es
     * válido y se conserva tal cual, céntimos incluidos.
     */
    @Test
    void acepta_un_saldo_inicial_negativo() {
        assertThat(cuentaConSaldo("-150.75").saldoInicial()).isEqualTo(new BigDecimal("-150.75"));
    }

    /** Empezar sin dinero es lo más común: el saldo cero es válido y queda como 0,00. */
    @Test
    void acepta_un_saldo_inicial_cero() {
        assertThat(cuentaConSaldo("0").saldoInicial()).isEqualTo(new BigDecimal("0.00"));
    }

    /**
     * El saldo siempre queda con exactamente dos decimales, venga como venga: sin decimales, con
     * uno o con ceros de más que no cambian el valor.
     *
     * <p>Se compara con {@code isEqualTo} y no por valor a propósito: así se comprueba también
     * la escala (la cantidad de decimales), que es justo lo que se normaliza.</p>
     *
     * @param escrito  saldo tal como llega
     * @param esperado saldo tal como debe quedar
     */
    @ParameterizedTest(name = "{0} queda como {1}")
    @CsvSource({"100, 100.00", "7.5, 7.50", "1.500, 1.50", "-3, -3.00"})
    void deja_el_saldo_siempre_con_dos_decimales(String escrito, String esperado) {
        BigDecimal saldo = cuentaConSaldo(escrito).saldoInicial();

        assertThat(saldo).isEqualTo(new BigDecimal(esperado));
        assertThat(saldo.scale()).isEqualTo(Cuenta.DECIMALES_DEL_SALDO);
    }

    /**
     * Por la normalización, dos cuentas con los mismos datos son iguales aunque el saldo se
     * escribiera {@code 100} en una y {@code 100.00} en otra. Sin ella, {@code BigDecimal} las
     * daría por distintas: compara también la cantidad de decimales. Es lo que permite que una
     * cuenta sea idéntica antes y después de pasar por la base de datos.
     */
    @Test
    void cien_y_cien_con_dos_decimales_dan_cuentas_iguales() {
        assertThat(cuentaConSaldo("100")).isEqualTo(cuentaConSaldo("100.00"));
    }

    /**
     * Un tercer decimal que no es cero se rechaza en lugar de redondearse: el dinero nunca se
     * redondea en silencio. 1,505 no se convierte en 1,51.
     */
    @Test
    void rechaza_un_saldo_con_tres_decimales() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> cuentaConSaldo("1.505"))
                .withMessageContaining("decimales");
    }

    /** El mayor saldo admitido, doce dígitos enteros y dos decimales, es válido. */
    @Test
    void acepta_el_mayor_saldo_admitido() {
        assertThat(cuentaConSaldo("999999999999.99").saldoInicial())
                .isEqualTo(new BigDecimal("999999999999.99"));
    }

    /**
     * Trece dígitos enteros se rechazan, también en negativo: superan lo que admite la columna
     * de la tabla y lo que acepta la API.
     *
     * @param saldo saldo con trece dígitos enteros
     */
    @ParameterizedTest(name = "rechaza {0}")
    @ValueSource(strings = {"1000000000000", "-1000000000000.00"})
    void rechaza_un_saldo_con_trece_digitos_enteros(String saldo) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> cuentaConSaldo(saldo))
                .withMessageContaining("enteros");
    }

    // ---------- Datos obligatorios ----------

    /**
     * Cada dato obligatorio que falta se rechaza al crear la cuenta, y el mensaje dice cuál.
     * Los dos indicadores ({@code predeterminada} y {@code archivada}) son {@code boolean}
     * primitivos y no pueden ser nulos, así que no se prueban aquí.
     *
     * @param campo nombre del dato que se deja sin valor
     */
    @ParameterizedTest(name = "rechaza {0} nulo")
    @ValueSource(strings = {"id", "tipo", "nombre", "saldoInicial", "fechaInicio"})
    void rechaza_un_valor_nulo_en_cada_campo_obligatorio(String campo) {
        assertThatNullPointerException()
                .isThrownBy(() -> new Cuenta(
                        campo.equals("id") ? null : ID,
                        campo.equals("tipo") ? null : TipoDeCuenta.AHORROS,
                        campo.equals("nombre") ? null : "Ahorros",
                        campo.equals("saldoInicial") ? null : BigDecimal.ZERO,
                        campo.equals("fechaInicio") ? null : FECHA,
                        false,
                        false,
                        0L))
                .withMessageContaining("obligatori");
    }

    /**
     * Los mensajes de los dos datos que la persona escribe dicen exactamente qué falta, sin
     * errores de redacción: pueden acabar en un registro que alguien tenga que leer.
     */
    @Test
    void los_mensajes_del_saldo_y_la_fecha_ausentes_son_claros() {
        assertThatNullPointerException()
                .isThrownBy(() -> new Cuenta(ID, TipoDeCuenta.AHORROS, "Ahorros", null, FECHA, false, false, 0L))
                .withMessage("El saldo inicial es obligatorio");
        assertThatNullPointerException()
                .isThrownBy(() -> new Cuenta(ID, TipoDeCuenta.AHORROS, "Ahorros", BigDecimal.ZERO, null, false, false, 0L))
                .withMessage("La fecha de inicio es obligatoria");
    }

    // ---------- Versión ----------

    /**
     * La versión cuenta cuántas veces se ha cambiado la cuenta y nunca baja de cero: una
     * negativa solo puede venir de un error del programa, así que se rechaza al crearla.
     */
    @Test
    void rechaza_una_version_negativa() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Cuenta(ID, TipoDeCuenta.AHORROS, "Ahorros", BigDecimal.ZERO, FECHA,
                        false, false, -1L))
                .withMessageContaining("versión");
    }

    // ---------- Renombrar ----------

    /**
     * Renombrar devuelve una cuenta nueva y deja la original intacta: un {@code record} no se
     * puede modificar, y así quien tenga la cuenta anterior nunca ve un cambio a medias. El resto
     * de los datos, versión incluida, pasa sin tocar: subir la versión es cosa de la base de
     * datos al guardar, no del dominio.
     */
    @Test
    void renombrar_devuelve_una_cuenta_nueva_sin_tocar_la_original() {
        Cuenta original = cuentaCompleta();

        Cuenta renombrada = original.renombrar("Banco nuevo");

        assertThat(renombrada).isNotSameAs(original);
        assertThat(renombrada.nombre()).isEqualTo("Banco nuevo");
        assertThat(original.nombre()).isEqualTo("Banco");
        assertThat(renombrada)
                .usingRecursiveComparison()
                .ignoringFields("nombre")
                .isEqualTo(original);
    }

    /** El nombre nuevo pasa por las mismas reglas que al crear: pierde los espacios sobrantes. */
    @Test
    void renombrar_quita_los_espacios_sobrantes() {
        assertThat(cuentaCompleta().renombrar("  Banco nuevo  ").nombre()).isEqualTo("Banco nuevo");
    }

    /**
     * Un nombre nuevo vacío, en blanco o demasiado largo se rechaza igual que al crear la
     * cuenta: renombrar no es una puerta trasera para saltarse las reglas.
     *
     * @param nombre nombre inválido
     */
    @ParameterizedTest(name = "rechaza [{0}]")
    @ValueSource(strings = {"", "   ", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void renombrar_rechaza_un_nombre_invalido(String nombre) {
        Cuenta original = cuentaCompleta();

        assertThatIllegalArgumentException().isThrownBy(() -> original.renombrar(nombre));
        assertThat(original.nombre()).isEqualTo("Banco");
    }

    /** Renombrar sin nombre es un error del programa y se rechaza como cualquier dato ausente. */
    @Test
    void renombrar_rechaza_un_nombre_nulo() {
        assertThatNullPointerException()
                .isThrownBy(() -> cuentaCompleta().renombrar(null))
                .withMessageContaining("nombre");
    }

    // ---------- Archivar y reactivar ----------

    /**
     * Archivar devuelve una cuenta nueva marcada como archivada, con todo lo demás igual, y no
     * toca la original.
     */
    @Test
    void archivar_devuelve_una_cuenta_nueva_sin_tocar_la_original() {
        Cuenta original = cuentaCompleta();

        Cuenta archivada = original.archivar();

        assertThat(archivada.archivada()).isTrue();
        assertThat(original.archivada()).isFalse();
        assertThat(archivada)
                .usingRecursiveComparison()
                .ignoringFields("archivada")
                .isEqualTo(original);
    }

    /** Reactivar es el camino de vuelta: quita la marca de archivada sin tocar la original. */
    @Test
    void reactivar_devuelve_una_cuenta_nueva_sin_tocar_la_original() {
        Cuenta archivada = cuentaCompleta().archivar();

        Cuenta reactivada = archivada.reactivar();

        assertThat(reactivada.archivada()).isFalse();
        assertThat(archivada.archivada()).isTrue();
        assertThat(reactivada).isEqualTo(cuentaCompleta());
    }

    /**
     * Cuenta con valores distintos de los de por defecto (versión 7, predeterminada, saldo
     * negativo) para que un dato que se pierda al renombrar o archivar no pase desapercibido.
     */
    private static Cuenta cuentaCompleta() {
        return new Cuenta(ID, TipoDeCuenta.CORRIENTE, "Banco", new BigDecimal("-20.50"), FECHA, true, false, 7L);
    }

    private static Cuenta cuentaConSaldo(String saldo) {
        return new Cuenta(ID, TipoDeCuenta.CORRIENTE, "Banco", new BigDecimal(saldo), FECHA, false, false, 0L);
    }

    private static Cuenta cuentaConNombre(String nombre) {
        return new Cuenta(ID, TipoDeCuenta.AHORROS, nombre, BigDecimal.ZERO, FECHA, false, false, 0L);
    }
}
