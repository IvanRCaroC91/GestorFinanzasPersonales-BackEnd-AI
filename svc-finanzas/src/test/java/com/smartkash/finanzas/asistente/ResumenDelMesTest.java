package com.smartkash.finanzas.asistente;

import com.smartkash.finanzas.asistente.adaptadores.ia.RedactorSimulado;
import com.smartkash.finanzas.asistente.aplicacion.GenerarResumenDelMes;
import com.smartkash.finanzas.asistente.dominio.ConsentimientoIaRequerido;
import com.smartkash.finanzas.asistente.dominio.HechosDelMes;
import com.smartkash.finanzas.asistente.dominio.OrigenDeResumen;
import com.smartkash.finanzas.asistente.dominio.Resumen;
import com.smartkash.finanzas.asistente.puertos.RedactorDeResumen;
import com.smartkash.finanzas.informes.dominio.CifrasDelMes;
import com.smartkash.finanzas.informes.dominio.EjecucionDelMes;
import com.smartkash.finanzas.informes.dominio.GastoDeCategoria;
import com.smartkash.finanzas.informes.dominio.LineaDeCategoria;
import com.smartkash.finanzas.informes.dominio.MesDeEvolucion;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del resumen del mes con lecturas falsas: hechos calculados, texto del redactor
 * verificado contra los hechos y plantilla cuando el redactor inventa, falla o tarda.
 */
class ResumenDelMesTest {

    private static final YearMonth MES = YearMonth.of(2026, 11);
    private static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");
    private static final UUID USUARIO = UUID.randomUUID();
    private static final UUID RESTAURANTES = UUID.randomUUID();
    private static final UUID MERCADO = UUID.randomUUID();

    private final LecturaFalsa lectura = new LecturaFalsa();
    private final AtomicInteger llamadas = new AtomicInteger();

    /**
     * Noviembre: ingresos 3.000.000, gastos 634.000 (Mercado 500.000, Restaurantes 134.000).
     * Agosto a octubre: gastos de 600.000 al mes, con Restaurantes en 100.000.
     */
    ResumenDelMesTest() {
        for (int i = 3; i >= 1; i--) {
            lectura.mes(MES.minusMonths(i), "3000000", "600000");
            lectura.gasto(MES.minusMonths(i), MERCADO, "Mercado", "500000");
            lectura.gasto(MES.minusMonths(i), RESTAURANTES, "Restaurantes", "100000");
        }
        lectura.mes(MES, "3000000", "634000");
        lectura.gasto(MES, MERCADO, "Mercado", "500000");
        lectura.gasto(MES, RESTAURANTES, "Restaurantes", "134000");
    }

    @Test
    void calcula_los_hechos_del_mes() {
        HechosDelMes hechos = generar(contar(new RedactorSimulado()), true).hechos();

        assertThat(hechos.ingresos()).isEqualByComparingTo("3000000");
        assertThat(hechos.gastos()).isEqualByComparingTo("634000");
        assertThat(hechos.balance()).isEqualByComparingTo("2366000");
        assertThat(hechos.variacionGasto()).isEqualByComparingTo("5.67");
        assertThat(hechos.categoriaConMasGasto().nombre()).isEqualTo("Mercado");
        assertThat(hechos.categoriaQueMasSubio().nombre()).isEqualTo("Restaurantes");
        assertThat(hechos.categoriaQueMasSubio().variacion()).isEqualByComparingTo("34.00");
        assertThat(hechos.categoriaQueMasSubio().promedioTresMeses()).isEqualByComparingTo("100000");
    }

    @Test
    void el_texto_de_la_ia_menciona_la_cifra_calculada_de_la_categoria_que_mas_subio() {
        Resumen resumen = generar(contar(new RedactorSimulado()), true);

        assertThat(resumen.origen()).isEqualTo(OrigenDeResumen.IA);
        assertThat(resumen.texto()).contains("Restaurantes", "34 %", "$134.000");
        assertThat(resumen.descargo()).containsIgnoringCase("no es asesoría financiera");
        assertThat(resumen.mes()).isEqualTo(MES);
        assertThat(resumen.creadoEn()).isEqualTo(AHORA);
        assertThat(resumen.id()).isNotNull();
    }

    @Test
    void un_redactor_que_inventa_un_numero_produce_la_plantilla_con_los_hechos() {
        RedactorDeResumen inventa = hechos -> new RedactorSimulado().redactar(hechos) + " Ahorraste un 47 % más.";

        Resumen resumen = generar(contar(inventa), true);

        assertThat(resumen.origen()).isEqualTo(OrigenDeResumen.PLANTILLA);
        assertThat(resumen.texto()).doesNotContain("47").contains("Restaurantes", "34 %");
        assertThat(llamadas).hasValue(1);
    }

    @Test
    void si_el_redactor_falla_o_tarda_se_usa_la_plantilla() {
        RedactorDeResumen falla = hechos -> {
            throw new IllegalStateException("Proveedor caído");
        };
        RedactorDeResumen tarda = hechos -> {
            try {
                Thread.sleep(5_000);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
            return "Tarde";
        };

        assertThat(generar(falla, true).origen()).isEqualTo(OrigenDeResumen.PLANTILLA);
        assertThat(generar(tarda, true).origen()).isEqualTo(OrigenDeResumen.PLANTILLA);
    }

    @Test
    void sin_consentimiento_falla_sin_llamar_al_redactor() {
        assertThatThrownBy(() -> generar(contar(new RedactorSimulado()), false))
                .isInstanceOf(ConsentimientoIaRequerido.class);
        assertThat(llamadas).hasValue(0);
    }

    @Test
    void un_mes_sin_movimientos_no_tiene_categorias_destacadas_ni_variacion() {
        LecturaFalsa vacia = new LecturaFalsa();
        for (int i = 3; i >= 0; i--) {
            vacia.mes(MES.minusMonths(i), "0", "0");
        }
        GenerarResumenDelMes caso = new GenerarResumenDelMes(vacia, usuario -> true, new RedactorSimulado(),
                Duration.ofMillis(300), Clock.fixed(AHORA, ZoneOffset.UTC));

        Resumen resumen = caso.generar(USUARIO, MES);

        assertThat(resumen.hechos().variacionGasto()).isNull();
        assertThat(resumen.hechos().categoriaConMasGasto()).isNull();
        assertThat(resumen.hechos().categoriaQueMasSubio()).isNull();
        assertThat(resumen.origen()).isEqualTo(OrigenDeResumen.IA);
    }

    private Resumen generar(RedactorDeResumen redactor, boolean consentimiento) {
        return new GenerarResumenDelMes(lectura, usuario -> consentimiento, redactor, Duration.ofMillis(300),
                Clock.fixed(AHORA, ZoneOffset.UTC)).generar(USUARIO, MES);
    }

    private RedactorDeResumen contar(RedactorDeResumen redactor) {
        return hechos -> {
            llamadas.incrementAndGet();
            return redactor.redactar(hechos);
        };
    }

    /** Lecturas de informes en memoria, de un solo usuario. */
    private static final class LecturaFalsa implements LecturaDeInformes {

        private final Map<YearMonth, MesDeEvolucion> meses = new HashMap<>();
        private final Map<YearMonth, List<GastoDeCategoria>> gastos = new HashMap<>();

        void mes(YearMonth mes, String ingresos, String gastosDelMes) {
            meses.put(mes, new MesDeEvolucion(mes, new BigDecimal(ingresos), new BigDecimal(gastosDelMes), false));
        }

        void gasto(YearMonth mes, UUID categoria, String nombre, String total) {
            gastos.computeIfAbsent(mes, clave -> new ArrayList<>())
                    .add(new GastoDeCategoria(categoria, nombre, null, null, new BigDecimal(total), 1, null));
        }

        @Override
        public List<MesDeEvolucion> evolucion(UUID usuarioId, YearMonth desde, YearMonth hasta) {
            List<MesDeEvolucion> resultado = new ArrayList<>();
            for (YearMonth mes = desde; !mes.isAfter(hasta); mes = mes.plusMonths(1)) {
                resultado.add(meses.getOrDefault(mes, new MesDeEvolucion(mes, BigDecimal.ZERO, BigDecimal.ZERO, true)));
            }
            return resultado;
        }

        @Override
        public List<GastoDeCategoria> gastoPorCategoria(UUID usuarioId, YearMonth mes, boolean incluirVacias) {
            return gastos.getOrDefault(mes, List.of());
        }

        @Override
        public EjecucionDelMes ejecucionDelMes(UUID usuarioId, YearMonth mes) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<LineaDeCategoria> lineasDeCategoria(UUID usuarioId, UUID categoriaId, YearMonth mes) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CifrasDelMes cifrasDelMes(UUID usuarioId, YearMonth mes) {
            throw new UnsupportedOperationException();
        }
    }
}
