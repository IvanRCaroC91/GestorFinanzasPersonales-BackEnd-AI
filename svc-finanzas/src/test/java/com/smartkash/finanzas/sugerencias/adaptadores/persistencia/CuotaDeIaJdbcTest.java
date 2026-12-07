package com.smartkash.finanzas.sugerencias.adaptadores.persistencia;

import com.smartkash.finanzas.EnParalelo;
import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.sugerencias.puertos.CuotaDeIa;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del contador diario de la IA contra PostgreSQL real: la reserva concede solo lo que
 * cabe en el límite, cada usuario y cada día cuentan por separado y, con peticiones simultáneas,
 * nunca se concede más de lo permitido.
 */
@SpringBootTest
class CuotaDeIaJdbcTest extends PruebaConContenedores {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 7);

    @Autowired
    private CuotaDeIa cuota;

    @Autowired
    private JdbcTemplate jdbc;

    private final UUID usuario = UUID.randomUUID();

    @Test
    void la_primera_reserva_del_dia_concede_lo_pedido_y_crea_el_contador() {
        assertThat(cuota.reservar(usuario, DIA, 1, 30)).isEqualTo(1);

        assertThat(contador(usuario, DIA)).isEqualTo(1);
    }

    @Test
    void las_reservas_se_acumulan_hasta_el_limite_y_despues_no_conceden_nada() {
        assertThat(cuota.reservar(usuario, DIA, 3, 5)).isEqualTo(3);
        assertThat(cuota.reservar(usuario, DIA, 3, 5)).isEqualTo(2);
        assertThat(cuota.reservar(usuario, DIA, 1, 5)).isZero();

        assertThat(contador(usuario, DIA)).isEqualTo(5);
    }

    @Test
    void un_lote_mayor_que_el_limite_recibe_solo_lo_que_cabe() {
        assertThat(cuota.reservar(usuario, DIA, 50, 30)).isEqualTo(30);

        assertThat(contador(usuario, DIA)).isEqualTo(30);
    }

    @Test
    void cada_dia_tiene_su_propio_contador() {
        cuota.reservar(usuario, DIA, 5, 5);

        assertThat(cuota.reservar(usuario, DIA.plusDays(1), 1, 5)).isEqualTo(1);
        assertThat(contador(usuario, DIA)).isEqualTo(5);
        assertThat(contador(usuario, DIA.plusDays(1))).isEqualTo(1);
    }

    @Test
    void la_cuota_agotada_de_un_usuario_no_afecta_a_otro() {
        UUID otro = UUID.randomUUID();
        cuota.reservar(usuario, DIA, 5, 5);

        assertThat(cuota.reservar(otro, DIA, 1, 5)).isEqualTo(1);
        assertThat(contador(otro, DIA)).isEqualTo(1);
    }

    @Test
    void con_limite_cero_no_concede_nada() {
        assertThat(cuota.reservar(usuario, DIA, 1, 0)).isZero();
        assertThat(cuota.reservar(usuario, DIA, 1, 0)).isZero();

        assertThat(contador(usuario, DIA)).isZero();
    }

    @Test
    void diez_peticiones_simultaneas_con_cuota_de_cinco_dejan_pasar_exactamente_cinco() {
        AtomicInteger concedidas = new AtomicInteger();
        ConcurrentLinkedQueue<Integer> respuestas = new ConcurrentLinkedQueue<>();

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(10, () -> {
            int obtenidas = cuota.reservar(usuario, DIA, 1, 5);
            respuestas.add(obtenidas);
            concedidas.addAndGet(obtenidas);
        });

        assertThat(resultado.errores()).isEmpty();
        assertThat(concedidas.get()).isEqualTo(5);
        assertThat(respuestas).hasSize(10).containsOnly(0, 1);
        assertThat(contador(usuario, DIA)).isEqualTo(5);
    }

    @Test
    void lotes_simultaneos_se_reparten_la_cuota_sin_pasarse() {
        AtomicInteger concedidas = new AtomicInteger();

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(10,
                () -> concedidas.addAndGet(cuota.reservar(usuario, DIA, 2, 5)));

        assertThat(resultado.errores()).isEmpty();
        assertThat(concedidas.get()).isEqualTo(5);
        assertThat(contador(usuario, DIA)).isEqualTo(5);
    }

    /**
     * Como todo repositorio de Spring, el adaptador entrega sus errores traducidos a la jerarquía
     * de acceso a datos; la causa sigue siendo el argumento inválido.
     */
    @Test
    void rechaza_reservar_menos_de_una_solicitud_o_con_limite_negativo() {
        assertThatThrownBy(() -> cuota.reservar(usuario, DIA, 0, 5))
                .hasRootCauseInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cuota.reservar(usuario, DIA, 1, -1))
                .hasRootCauseInstanceOf(IllegalArgumentException.class);
        assertThat(contador(usuario, DIA)).isZero();
    }

    private int contador(UUID dueno, LocalDate dia) {
        Integer valor = jdbc.queryForObject(
                "SELECT coalesce(sum(contador), 0) FROM uso_ia WHERE usuario_ref = ? AND dia = ?",
                Integer.class, dueno, dia);
        return valor == null ? 0 : valor;
    }
}
