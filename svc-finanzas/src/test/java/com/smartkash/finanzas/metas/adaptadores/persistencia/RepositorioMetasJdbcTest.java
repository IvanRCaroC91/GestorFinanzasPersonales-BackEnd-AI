package com.smartkash.finanzas.metas.adaptadores.persistencia;

import com.smartkash.finanzas.EnParalelo;
import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.metas.aplicacion.ConsultarMetas;
import com.smartkash.finanzas.metas.aplicacion.CrearMeta;
import com.smartkash.finanzas.metas.aplicacion.RegistrarAporte;
import com.smartkash.finanzas.metas.dominio.Aporte;
import com.smartkash.finanzas.metas.dominio.ReglaDeMetaIncumplida;
import com.smartkash.finanzas.metas.dominio.SituacionDeMeta;
import com.smartkash.finanzas.metas.dominio.TipoDeAporte;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de los adaptadores de metas contra PostgreSQL real, con peticiones simultáneas: el
 * bloqueo de la meta impide que dos retiros la dejen en negativo y que un reintento con la
 * misma clave registre dos aportes.
 */
@SpringBootTest
class RepositorioMetasJdbcTest extends PruebaConContenedores {

    private static final int HILOS = 8;
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/Bogota"));

    @Autowired
    private CrearMeta crearMeta;

    @Autowired
    private RegistrarAporte registrarAporte;

    @Autowired
    private ConsultarMetas consultarMetas;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void retiros_simultaneos_nunca_dejan_lo_aportado_en_negativo() {
        UUID usuario = UUID.randomUUID();
        UUID meta = crearMeta.crear(usuario, "Viaje", new BigDecimal("1000000"), HOY.plusMonths(6)).id();
        registrarAporte.registrar(usuario, meta, aporte(TipoDeAporte.APORTE, "100000"), null);

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS,
                () -> registrarAporte.registrar(usuario, meta, aporte(TipoDeAporte.RETIRO, "30000"), null));

        assertThat(resultado.exitos()).isEqualTo(3);
        assertThat(resultado.errores()).hasSize(HILOS - 3)
                .allSatisfy(error -> assertThat(error).isInstanceOfSatisfying(ReglaDeMetaIncumplida.class,
                        e -> assertThat(e.motivo())
                                .isEqualTo(ReglaDeMetaIncumplida.Motivo.RETIRO_SUPERA_LO_APORTADO)));
        assertThat(consultarMetas.consultar(usuario).getFirst().aportado()).isEqualTo(new BigDecimal("10000.00"));
    }

    @Test
    void reintentos_simultaneos_con_la_misma_clave_registran_un_solo_aporte_y_responden_lo_mismo() {
        UUID usuario = UUID.randomUUID();
        UUID meta = crearMeta.crear(usuario, "Viaje", new BigDecimal("1000000"), HOY.plusMonths(6)).id();
        List<SituacionDeMeta> respuestas = new CopyOnWriteArrayList<>();

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(HILOS, () -> respuestas.add(
                registrarAporte.registrar(usuario, meta, aporte(TipoDeAporte.APORTE, "250000"), "reintento-1")));

        assertThat(resultado.exitos()).isEqualTo(HILOS);
        assertThat(respuestas).hasSize(HILOS).allSatisfy(r -> assertThat(r).isEqualTo(respuestas.getFirst()));
        assertThat(respuestas.getFirst().aportado()).isEqualTo(new BigDecimal("250000.00"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM aportes_meta WHERE meta_id = ?", Integer.class, meta))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM idempotencia WHERE clave = 'reintento-1' AND usuario_ref = ?",
                Integer.class, usuario)).isEqualTo(1);
    }

    @Test
    void la_respuesta_guardada_conserva_todos_los_datos_de_la_meta() {
        UUID usuario = UUID.randomUUID();
        UUID meta = crearMeta.crear(usuario, "Fondo de emergencia", new BigDecimal("6000000"), HOY.plusMonths(12)).id();

        SituacionDeMeta original = registrarAporte.registrar(usuario, meta, aporte(TipoDeAporte.APORTE, "1200000"),
                "clave-completa");
        SituacionDeMeta repetida = registrarAporte.registrar(usuario, meta, aporte(TipoDeAporte.APORTE, "1200000"),
                "clave-completa");

        assertThat(repetida).isEqualTo(original);
        assertThat(repetida.nombre()).isEqualTo("Fondo de emergencia");
        assertThat(repetida.progreso()).isEqualTo(new BigDecimal("20.00"));
        assertThat(repetida.aporteMensualRequerido()).isEqualTo(new BigDecimal("400000.00"));
    }

    @Test
    void consultar_solo_devuelve_las_metas_del_usuario() {
        UUID ana = UUID.randomUUID();
        UUID luis = UUID.randomUUID();
        UUID deAna = crearMeta.crear(ana, "Viaje", new BigDecimal("100"), HOY.plusMonths(1)).id();
        crearMeta.crear(luis, "Moto", new BigDecimal("100"), HOY.plusMonths(1));

        assertThat(consultarMetas.consultar(ana)).extracting(SituacionDeMeta::id).containsExactly(deAna);
    }

    private static Aporte aporte(TipoDeAporte tipo, String importe) {
        return new Aporte(tipo, new BigDecimal(importe), HOY);
    }
}
