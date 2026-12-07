package com.smartkash.finanzas.metas.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del dominio de las metas de ahorro: progreso, aporte mensual requerido, estados y la
 * regla de que lo aportado nunca queda en negativo.
 */
class MetaTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 6);

    // ---------- Progreso y aporte requerido ----------

    @Test
    void meta_de_seis_millones_a_doce_meses_con_un_millon_doscientos_va_al_veinte_por_ciento_y_pide_cuatrocientos_mil() {
        Meta meta = meta("6000000", HOY.plusMonths(12), "1200000");

        assertThat(meta.progreso()).isEqualByComparingTo("20.00").hasScaleOf(2);
        assertThat(meta.aporteMensualRequerido(HOY)).isEqualTo(new BigDecimal("400000.00"));
        assertThat(meta.estado(HOY)).isEqualTo(EstadoDeMeta.ACTIVA);
    }

    @Test
    void meta_de_tres_millones_con_setecientos_cincuenta_mil_va_al_veinticinco_por_ciento() {
        assertThat(meta("3000000", HOY.plusMonths(6), "750000").progreso()).isEqualTo(new BigDecimal("25.00"));
    }

    @Test
    void el_aporte_requerido_se_redondea_hacia_arriba_para_no_quedarse_corto() {
        assertThat(meta("1000000", HOY.plusMonths(3), "0").aporteMensualRequerido(HOY))
                .isEqualTo(new BigDecimal("333333.34"));
    }

    @Test
    void con_menos_de_un_mes_restante_se_pide_todo_lo_que_falta() {
        assertThat(meta("1000000", HOY.plusDays(20), "400000").aporteMensualRequerido(HOY))
                .isEqualTo(new BigDecimal("600000.00"));
    }

    @Test
    void una_meta_nueva_empieza_en_cero_y_activa() {
        Meta meta = Meta.nueva(UUID.randomUUID(), "  Viaje  ", new BigDecimal("6000000"), HOY.plusMonths(12), HOY);

        assertThat(meta.nombre()).isEqualTo("Viaje");
        assertThat(meta.aportado()).isEqualTo(new BigDecimal("0.00"));
        assertThat(meta.objetivo()).isEqualTo(new BigDecimal("6000000.00"));
        assertThat(meta.progreso()).isEqualTo(new BigDecimal("0.00"));
        assertThat(meta.aporteMensualRequerido(HOY)).isEqualTo(new BigDecimal("500000.00"));
        assertThat(meta.estado(HOY)).isEqualTo(EstadoDeMeta.ACTIVA);
    }

    // ---------- Estados ----------

    @Test
    void el_aporte_que_completa_una_meta_al_noventa_y_cinco_por_ciento_la_deja_cumplida() {
        Meta meta = meta("6000000", HOY.plusMonths(4), "5700000");
        assertThat(meta.progreso()).isEqualTo(new BigDecimal("95.00"));

        Meta cumplida = meta.con(aporte(TipoDeAporte.APORTE, "300000"), HOY);

        assertThat(cumplida.estado(HOY)).isEqualTo(EstadoDeMeta.CUMPLIDA);
        assertThat(cumplida.progreso()).isEqualTo(new BigDecimal("100.00"));
        assertThat(cumplida.aporteMensualRequerido(HOY)).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void una_meta_incompleta_con_la_fecha_objetivo_pasada_esta_vencida_y_pide_lo_que_falta() {
        Meta meta = meta("1000000", HOY.minusDays(1), "250000");

        assertThat(meta.estado(HOY)).isEqualTo(EstadoDeMeta.VENCIDA);
        assertThat(meta.aporteMensualRequerido(HOY)).isEqualTo(new BigDecimal("750000.00"));
    }

    @Test
    void una_meta_completa_sigue_cumplida_aunque_su_fecha_haya_pasado() {
        assertThat(meta("1000000", HOY.minusMonths(2), "1000000").estado(HOY)).isEqualTo(EstadoDeMeta.CUMPLIDA);
    }

    @Test
    void un_retiro_que_baja_de_la_meta_la_devuelve_a_activa() {
        Meta meta = meta("1000000", HOY.plusMonths(2), "1000000");

        assertThat(meta.con(aporte(TipoDeAporte.RETIRO, "1"), HOY).estado(HOY)).isEqualTo(EstadoDeMeta.ACTIVA);
    }

    @Test
    void una_meta_cancelada_no_admite_aportes() {
        Meta cancelada = new Meta(UUID.randomUUID(), "Moto", new BigDecimal("100"), HOY.plusMonths(1),
                BigDecimal.ZERO, true);

        assertThat(cancelada.estado(HOY)).isEqualTo(EstadoDeMeta.CANCELADA);
        assertThatThrownBy(() -> cancelada.con(aporte(TipoDeAporte.APORTE, "10"), HOY))
                .isInstanceOfSatisfying(ReglaDeMetaIncumplida.class,
                        e -> assertThat(e.motivo()).isEqualTo(ReglaDeMetaIncumplida.Motivo.META_CANCELADA));
    }

    // ---------- Aportes y retiros ----------

    @Test
    void aportes_y_retiros_suman_y_restan_de_lo_aportado() {
        Meta meta = meta("1000000", HOY.plusMonths(5), "100000")
                .con(aporte(TipoDeAporte.APORTE, "50000.50"), HOY)
                .con(aporte(TipoDeAporte.RETIRO, "20000"), HOY);

        assertThat(meta.aportado()).isEqualTo(new BigDecimal("130000.50"));
    }

    @Test
    void se_puede_retirar_exactamente_todo_lo_aportado() {
        Meta meta = meta("1000000", HOY.plusMonths(5), "100000");

        assertThat(meta.con(aporte(TipoDeAporte.RETIRO, "100000"), HOY).aportado())
                .isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void un_retiro_mayor_que_lo_aportado_se_rechaza_y_no_cambia_la_meta() {
        Meta meta = meta("1000000", HOY.plusMonths(5), "100000");

        assertThatThrownBy(() -> meta.con(aporte(TipoDeAporte.RETIRO, "100000.01"), HOY))
                .isInstanceOfSatisfying(ReglaDeMetaIncumplida.class, e -> assertThat(e.motivo())
                        .isEqualTo(ReglaDeMetaIncumplida.Motivo.RETIRO_SUPERA_LO_APORTADO));
        assertThat(meta.aportado()).isEqualTo(new BigDecimal("100000.00"));
    }

    @Test
    void un_aporte_con_fecha_futura_se_rechaza() {
        Meta meta = meta("1000000", HOY.plusMonths(5), "0");
        Aporte manana = new Aporte(TipoDeAporte.APORTE, new BigDecimal("10"), HOY.plusDays(1));

        assertThatThrownBy(() -> meta.con(manana, HOY))
                .isInstanceOfSatisfying(ReglaDeMetaIncumplida.class,
                        e -> assertThat(e.motivo()).isEqualTo(ReglaDeMetaIncumplida.Motivo.FECHA_FUTURA));
    }

    @Test
    void lo_aportado_nunca_puede_ser_negativo() {
        assertThatThrownBy(() -> meta("1000", HOY.plusMonths(1), "-0.01"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Validaciones de la meta ----------

    @Test
    void una_meta_nueva_con_fecha_objetivo_pasada_se_rechaza_y_con_la_de_hoy_se_acepta() {
        assertThatThrownBy(() -> Meta.nueva(UUID.randomUUID(), "Viaje", new BigDecimal("100"), HOY.minusDays(1), HOY))
                .isInstanceOfSatisfying(ReglaDeMetaIncumplida.class, e -> assertThat(e.motivo())
                        .isEqualTo(ReglaDeMetaIncumplida.Motivo.FECHA_OBJETIVO_PASADA));
        assertThat(Meta.nueva(UUID.randomUUID(), "Viaje", new BigDecimal("100"), HOY, HOY).fechaObjetivo())
                .isEqualTo(HOY);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void el_nombre_es_obligatorio(String nombre) {
        assertThatThrownBy(() -> new Meta(UUID.randomUUID(), nombre, BigDecimal.TEN, HOY, BigDecimal.ZERO, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void el_nombre_admite_hasta_sesenta_caracteres() {
        new Meta(UUID.randomUUID(), "a".repeat(60), BigDecimal.TEN, HOY, BigDecimal.ZERO, false);

        assertThatThrownBy(() -> new Meta(UUID.randomUUID(), "a".repeat(61), BigDecimal.TEN, HOY, BigDecimal.ZERO, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "10.001", "1000000000000"})
    void el_objetivo_es_dinero_positivo_con_dos_decimales_y_doce_digitos_enteros(String objetivo) {
        assertThatThrownBy(() -> meta(objetivo, HOY.plusMonths(1), "0"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Validaciones del aporte ----------

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5", "1.001", "1000000000000"})
    void el_importe_del_aporte_es_dinero_positivo(String importe) {
        assertThatThrownBy(() -> aporte(TipoDeAporte.APORTE, importe))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void la_huella_identifica_el_contenido_del_aporte_sin_importar_los_ceros_decimales() {
        String huella = aporte(TipoDeAporte.APORTE, "1000").huella();

        assertThat(huella).hasSize(64).matches("[0-9a-f]+");
        assertThat(aporte(TipoDeAporte.APORTE, "1000.00").huella()).isEqualTo(huella);
        assertThat(aporte(TipoDeAporte.APORTE, "1000.01").huella()).isNotEqualTo(huella);
        assertThat(aporte(TipoDeAporte.RETIRO, "1000").huella()).isNotEqualTo(huella);
        assertThat(new Aporte(TipoDeAporte.APORTE, new BigDecimal("1000"), HOY.minusDays(1)).huella())
                .isNotEqualTo(huella);
    }

    private static Meta meta(String objetivo, LocalDate fechaObjetivo, String aportado) {
        return new Meta(UUID.randomUUID(), "Meta", new BigDecimal(objetivo), fechaObjetivo, new BigDecimal(aportado),
                false);
    }

    private static Aporte aporte(TipoDeAporte tipo, String importe) {
        return new Aporte(tipo, new BigDecimal(importe), HOY);
    }
}
