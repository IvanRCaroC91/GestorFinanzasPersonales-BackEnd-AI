package com.smartkash.finanzas.movimientos.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reglas del movimiento, de sus líneas y del comercio.
 */
class MovimientoTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 12, 5);
    private static final Instant AHORA = Instant.parse("2026-12-06T15:00:00Z");
    private static final UUID MERCADO = UUID.randomUUID();
    private static final UUID ASEO = UUID.randomUUID();

    // ---------- Ingreso ----------

    @Test
    void un_ingreso_lleva_importe_y_categoria_sin_comercio_ni_lineas() {
        UUID salario = UUID.randomUUID();

        Movimiento ingreso = Movimiento.ingreso(UUID.randomUUID(), new BigDecimal("4500000"), FECHA, salario,
                "  Salario de diciembre ", null, AHORA);

        assertThat(ingreso.tipo()).isEqualTo(TipoDeMovimiento.INGRESO);
        assertThat(ingreso.importe()).isEqualTo(new BigDecimal("4500000.00"));
        assertThat(ingreso.categoriaId()).isEqualTo(salario);
        assertThat(ingreso.comercioId()).isNull();
        assertThat(ingreso.lineas()).isEmpty();
        assertThat(ingreso.descripcion()).isEqualTo("Salario de diciembre");
        assertThat(ingreso.estado()).isEqualTo(EstadoDeMovimiento.EFECTIVO);
        assertThat(ingreso.origen()).isEqualTo(OrigenDeMovimiento.MANUAL);
        assertThat(ingreso.version()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "10.001", "1000000000000"})
    void rechaza_un_importe_fuera_de_las_reglas(String importe) {
        assertThatThrownBy(() -> Movimiento.ingreso(UUID.randomUUID(), new BigDecimal(importe), FECHA,
                UUID.randomUUID(), "Salario", null, AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void el_importe_maximo_es_999_999_999_999_99() {
        Movimiento ingreso = Movimiento.ingreso(UUID.randomUUID(), new BigDecimal("999999999999.99"), FECHA,
                UUID.randomUUID(), "Premio", null, AHORA);

        assertThat(ingreso.importe()).isEqualTo(new BigDecimal("999999999999.99"));
    }

    @Test
    void rechaza_descripcion_vacia_o_larga_y_notas_largas() {
        UUID categoria = UUID.randomUUID();
        BigDecimal importe = BigDecimal.TEN;

        assertThatThrownBy(() -> Movimiento.ingreso(UUID.randomUUID(), importe, FECHA, categoria, "  ", null, AHORA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Movimiento.ingreso(UUID.randomUUID(), importe, FECHA, categoria, "d".repeat(141), null, AHORA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Movimiento.ingreso(UUID.randomUUID(), importe, FECHA, categoria, "Salario", "n".repeat(501), AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void las_notas_en_blanco_se_guardan_como_nulas() {
        Movimiento ingreso = Movimiento.ingreso(UUID.randomUUID(), BigDecimal.TEN, FECHA, UUID.randomUUID(),
                "Salario", "   ", AHORA);

        assertThat(ingreso.notas()).isNull();
    }

    // ---------- Gasto ----------

    @Test
    void el_importe_del_gasto_es_la_suma_de_sus_lineas() {
        Comercio exito = new Comercio(UUID.randomUUID(), "Éxito", MERCADO, 0L);

        Movimiento gasto = Movimiento.gasto(UUID.randomUUID(), FECHA, exito, null, null, List.of(
                linea(1, "Arroz", "2", "8500", MERCADO),
                linea(2, "Jabón", "1", "12000.50", ASEO)), AHORA);

        assertThat(gasto.tipo()).isEqualTo(TipoDeMovimiento.GASTO);
        assertThat(gasto.importe()).isEqualTo(new BigDecimal("20500.50"));
        assertThat(gasto.comercioId()).isEqualTo(exito.id());
        assertThat(gasto.comercio()).isEqualTo("Éxito");
        assertThat(gasto.categoriaId()).isNull();
        assertThat(gasto.descripcion()).isEqualTo("Éxito");
        assertThat(gasto.lineas()).extracting(LineaDeGasto::categoriaId).containsExactly(MERCADO, ASEO);
    }

    @Test
    void un_gasto_necesita_entre_1_y_100_lineas_numeradas_desde_1() {
        Comercio exito = new Comercio(UUID.randomUUID(), "Éxito", MERCADO, 0L);
        List<LineaDeGasto> cientoUna = java.util.stream.IntStream.rangeClosed(1, 101)
                .mapToObj(n -> linea(n, "Producto", "1", "1", MERCADO)).toList();

        assertThatThrownBy(() -> Movimiento.gasto(UUID.randomUUID(), FECHA, exito, null, null, List.of(), AHORA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Movimiento.gasto(UUID.randomUUID(), FECHA, exito, null, null, cientoUna, AHORA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Movimiento.gasto(UUID.randomUUID(), FECHA, exito, null, null,
                List.of(linea(2, "Arroz", "1", "1", MERCADO)), AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void un_gasto_no_puede_tener_un_importe_distinto_de_la_suma_de_sus_lineas() {
        assertThatThrownBy(() -> new Movimiento(UUID.randomUUID(), TipoDeMovimiento.GASTO, new BigDecimal("99"),
                FECHA, null, UUID.randomUUID(), "Éxito", "Compra", null, EstadoDeMovimiento.EFECTIVO,
                OrigenDeMovimiento.MANUAL, List.of(linea(1, "Arroz", "1", "10", MERCADO)), AHORA, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El importe del gasto debe ser la suma de sus líneas");
    }

    @Test
    void un_ingreso_no_puede_llevar_comercio_ni_lineas() {
        assertThatThrownBy(() -> new Movimiento(UUID.randomUUID(), TipoDeMovimiento.INGRESO, new BigDecimal("10"),
                FECHA, UUID.randomUUID(), UUID.randomUUID(), "Éxito", "Salario", null, EstadoDeMovimiento.EFECTIVO,
                OrigenDeMovimiento.MANUAL, List.of(), AHORA, 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Línea ----------

    @Test
    void la_linea_normaliza_cantidad_y_valor() {
        LineaDeGasto linea = linea(1, "  Arroz ", "2", "8500", MERCADO);

        assertThat(linea.descripcion()).isEqualTo("Arroz");
        assertThat(linea.cantidad()).isEqualTo(new BigDecimal("2.000"));
        assertThat(linea.valorTotal()).isEqualTo(new BigDecimal("8500.00"));
    }

    @Test
    void la_linea_rechaza_valores_fuera_de_las_reglas() {
        assertThatThrownBy(() -> linea(1, "Arroz", "0", "10", MERCADO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> linea(1, "Arroz", "1.0001", "10", MERCADO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> linea(1, "Arroz", "1", "0", MERCADO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> linea(1, "Arroz", "1", "1.001", MERCADO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> linea(1, " ", "1", "1", MERCADO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> linea(1, "a".repeat(201), "1", "1", MERCADO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> linea(0, "Arroz", "1", "1", MERCADO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> linea(1, "Arroz", "1", "1", null)).isInstanceOf(NullPointerException.class);
    }

    // ---------- Comercio ----------

    @Test
    void el_comercio_limpia_su_nombre_y_cambia_de_categoria_con_una_copia() {
        Comercio exito = new Comercio(UUID.randomUUID(), "  Éxito  ", MERCADO, 2L);

        Comercio cambiado = exito.conCategoria(ASEO);

        assertThat(exito.nombre()).isEqualTo("Éxito");
        assertThat(cambiado.categoriaId()).isEqualTo(ASEO);
        assertThat(exito.categoriaId()).isEqualTo(MERCADO);
        assertThat(cambiado.version()).isEqualTo(2L);
    }

    @Test
    void el_comercio_rechaza_un_nombre_vacio_o_largo() {
        assertThatThrownBy(() -> new Comercio(UUID.randomUUID(), " ", MERCADO, 0L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Comercio(UUID.randomUUID(), "c".repeat(101), MERCADO, 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static LineaDeGasto linea(int numero, String descripcion, String cantidad, String valor, UUID categoria) {
        return new LineaDeGasto(UUID.randomUUID(), numero, descripcion, new BigDecimal(cantidad),
                new BigDecimal(valor), categoria);
    }
}
