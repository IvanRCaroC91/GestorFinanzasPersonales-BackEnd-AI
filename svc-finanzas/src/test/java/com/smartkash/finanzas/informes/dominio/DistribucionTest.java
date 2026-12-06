package com.smartkash.finanzas.informes.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Distribución del gasto del mes por categoría y detalle de los productos de una categoría.
 */
class DistribucionTest {

    @Test
    void ordena_de_mayor_a_menor_gasto_y_reparte_la_participacion_sin_perder_centesimas() {
        GastoDeCategoria aseo = gasto("Aseo", "50000", null);
        GastoDeCategoria mercado = gasto("Mercado", "640000", "800000");
        GastoDeCategoria ropa = gasto("Ropa", "30000", null);

        List<Distribucion.Parte> partes = Distribucion.de(List.of(aseo, ropa, mercado)).partes();

        assertThat(partes).extracting(Distribucion.Parte::gasto).containsExactly(mercado, aseo, ropa);
        assertThat(partes).extracting(Distribucion.Parte::participacion).containsExactly(
                new BigDecimal("88.89"), new BigDecimal("6.94"), new BigDecimal("4.17"));
    }

    @Test
    void las_participaciones_suman_exactamente_cien_aunque_el_reparto_no_sea_exacto() {
        List<GastoDeCategoria> siete = IntStream.rangeClosed(1, 7)
                .mapToObj(i -> gasto("Categoría " + i, "1", null)).toList();

        List<Distribucion.Parte> partes = Distribucion.de(siete).partes();

        assertThat(partes.stream().map(Distribucion.Parte::participacion).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualTo(new BigDecimal("100.00"));
        assertThat(partes).extracting(Distribucion.Parte::participacion)
                .containsOnly(new BigDecimal("14.29"), new BigDecimal("14.28"));
    }

    @Test
    void sin_gasto_las_participaciones_son_cero() {
        List<Distribucion.Parte> partes = Distribucion.de(List.of(gasto("Mercado", "0", null),
                gasto("Aseo", "0", null))).partes();

        assertThat(partes).extracting(Distribucion.Parte::participacion)
                .containsExactly(new BigDecimal("0.00"), new BigDecimal("0.00"));
        assertThat(Distribucion.de(List.of()).partes()).isEmpty();
    }

    @Test
    void el_porcentaje_usado_solo_existe_si_hay_presupuesto() {
        assertThat(gasto("Mercado", "50", "200").porcentajeUsado()).isEqualTo(new BigDecimal("25.00"));
        assertThat(gasto("Mercado", "50", null).porcentajeUsado()).isNull();
    }

    @Test
    void el_detalle_suma_el_valor_de_sus_lineas() {
        LineaDeCategoria arroz = new LineaDeCategoria(UUID.randomUUID(), LocalDate.of(2026, 11, 5), "Éxito",
                "Arroz", new BigDecimal("2.000"), new BigDecimal("8500.00"));
        LineaDeCategoria leche = new LineaDeCategoria(UUID.randomUUID(), LocalDate.of(2026, 11, 3), "D1",
                "Leche", new BigDecimal("1.000"), new BigDecimal("4000.50"));

        DetalleDeCategoria detalle = new DetalleDeCategoria(UUID.randomUUID(), YearMonth.of(2026, 11),
                List.of(arroz, leche));

        assertThat(detalle.total()).isEqualTo(new BigDecimal("12500.50"));
        assertThat(new DetalleDeCategoria(UUID.randomUUID(), YearMonth.of(2026, 11), List.of()).total())
                .isEqualTo(new BigDecimal("0.00"));
    }

    private static GastoDeCategoria gasto(String nombre, String total, String limite) {
        return new GastoDeCategoria(UUID.randomUUID(), nombre, "#43A047", "shopping-cart", new BigDecimal(total),
                1, limite == null ? null : new BigDecimal(limite));
    }
}
