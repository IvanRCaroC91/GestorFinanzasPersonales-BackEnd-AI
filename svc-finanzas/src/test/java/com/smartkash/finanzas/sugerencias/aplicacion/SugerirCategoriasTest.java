package com.smartkash.finanzas.sugerencias.aplicacion;

import com.smartkash.finanzas.EnParalelo;
import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.ElementoAClasificar;
import com.smartkash.finanzas.sugerencias.dominio.LoteDeSugerenciasInvalido;
import com.smartkash.finanzas.sugerencias.dominio.MotivoDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.OrigenDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.SolicitudAlProveedor;
import com.smartkash.finanzas.sugerencias.dominio.Sugerencia;
import com.smartkash.finanzas.sugerencias.dominio.SugerenciaDeElemento;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reglas del caso de uso de sugerencias: el orden de clasificación, el consentimiento, la cuota
 * diaria, la minimización de datos, el aislamiento entre usuarios y el lote.
 */
class SugerirCategoriasTest {

    /** 7 de diciembre de 2026 a las 04:00 UTC: en Bogotá todavía es el día 6 a las 23:00. */
    private static final Instant AHORA = Instant.parse("2026-12-07T04:00:00Z");
    private static final LocalDate HOY_EN_BOGOTA = LocalDate.of(2026, 12, 6);
    private static final int CUOTA_DIARIA = 30;
    private static final Duration TIEMPO_MAXIMO = Duration.ofMillis(300);

    private final UUID ana = UUID.randomUUID();
    private final UUID luis = UUID.randomUUID();

    private final Falsos.Catalogo catalogo = new Falsos.Catalogo();
    private final Falsos.Reglas reglas = new Falsos.Reglas();
    private final Falsos.Consentimiento consentimiento = new Falsos.Consentimiento();
    private final Falsos.Cuota cuota = new Falsos.Cuota();
    private final Falsos.Proveedor proveedor = new Falsos.Proveedor();

    private final UUID transporte = catalogo.agregar(ana, TipoDeMovimiento.GASTO, "Transporte");
    private final UUID salud = catalogo.agregar(ana, TipoDeMovimiento.GASTO, "Salud");
    private final UUID salario = catalogo.agregar(ana, TipoDeMovimiento.INGRESO, "Salario");

    private final SugerirCategorias sugerir = casoDeUso(CUOTA_DIARIA, AHORA);

    // ---------- Orden de clasificación ----------

    @Test
    void con_regla_de_comercio_no_se_llama_al_proveedor() {
        reglas.agregar(ana, "Uber", transporte);
        consentimiento.autorizar(ana);

        Sugerencia sugerencia = sugerir.sugerir(ana, gasto("Viaje al trabajo", "  uber "));

        assertThat(sugerencia).isEqualTo(Sugerencia.porReglaDeUsuario(transporte));
        assertThat(sugerencia.confianza()).isEqualTo(new BigDecimal("1.00"));
        assertThat(proveedor.llamadas()).isZero();
        assertThat(consentimiento.consultas()).isZero();
        assertThat(cuota.usados(ana, HOY_EN_BOGOTA)).isZero();
    }

    @Test
    void la_regla_de_un_comercio_no_se_aplica_a_un_ingreso() {
        reglas.agregar(ana, "Empresa SAS", transporte);
        consentimiento.autorizar(ana);

        Sugerencia sugerencia = sugerir.sugerir(ana, ingreso("Pago de nómina", "Empresa SAS"));

        assertThat(sugerencia.origen()).isEqualTo(OrigenDeSugerencia.IA);
        assertThat(sugerencia.categoriaId()).isEqualTo(salario);
        assertThat(proveedor.recibidas().getFirst().candidatas())
                .extracting(CategoriaCandidata::id).containsExactly(salario);
    }

    @Test
    void con_consentimiento_y_cuota_se_sugiere_por_ia_y_se_gasta_una_solicitud() {
        consentimiento.autorizar(ana);
        proveedor.responder(s -> Optional.of(new RespuestaDelProveedor(salud, new BigDecimal("0.7"))));

        Sugerencia sugerencia = sugerir.sugerir(ana, gasto("Medicamentos", "Droguería La Salud"));

        assertThat(sugerencia).isEqualTo(Sugerencia.porIa(salud, new BigDecimal("0.70")));
        assertThat(proveedor.llamadas()).isEqualTo(1);
        assertThat(cuota.usados(ana, HOY_EN_BOGOTA)).isEqualTo(1);
    }

    @Test
    void sin_consentimiento_no_se_llama_al_proveedor_ni_se_gasta_cuota() {
        Sugerencia sugerencia = sugerir.sugerir(ana, gasto("Medicamentos", "Droguería La Salud"));

        assertThat(sugerencia).isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.SIN_CONSENTIMIENTO));
        assertThat(proveedor.llamadas()).isZero();
        assertThat(cuota.usados(ana, HOY_EN_BOGOTA)).isZero();
    }

    @Test
    void si_no_se_puede_consultar_el_consentimiento_se_trata_como_no_concedido() {
        consentimiento.autorizar(ana);
        consentimiento.fallarSiempre();

        Sugerencia sugerencia = sugerir.sugerir(ana, gasto("Medicamentos", null));

        assertThat(sugerencia).isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.SIN_CONSENTIMIENTO));
        assertThat(proveedor.llamadas()).isZero();
    }

    @Test
    void sin_categorias_del_tipo_no_se_consulta_nada() {
        UUID nuevo = UUID.randomUUID();
        consentimiento.autorizar(nuevo);

        Sugerencia sugerencia = sugerir.sugerir(nuevo, gasto("Medicamentos", null));

        assertThat(sugerencia).isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.SIN_CANDIDATAS));
        assertThat(consentimiento.consultas()).isZero();
        assertThat(proveedor.llamadas()).isZero();
        assertThat(cuota.usados(nuevo, HOY_EN_BOGOTA)).isZero();
    }

    // ---------- La sugerencia no modifica datos ----------

    @Test
    void pedir_una_sugerencia_no_cambia_ningun_dato() {
        reglas.agregar(ana, "Uber", transporte);
        consentimiento.autorizar(ana);
        List<CategoriaCandidata> categoriasAntes = catalogo.todas();
        Map<String, UUID> reglasAntes = reglas.todas();

        sugerir.sugerir(ana, gasto("Viaje", "Uber"));
        sugerir.sugerir(ana, gasto("Medicamentos", "Droguería La Salud"));

        assertThat(catalogo.todas()).isEqualTo(categoriasAntes);
        assertThat(reglas.todas()).isEqualTo(reglasAntes);
    }

    // ---------- Minimización de datos ----------

    @Test
    void la_carga_enviada_al_proveedor_no_contiene_correo_documento_ni_telefono() {
        consentimiento.autorizar(ana);

        sugerir.sugerir(ana, new ConsultaDeSugerencia("Pago a juan@mail.com 3001234567 cc 1023456789",
                "Juan 315 987 6543", "900123456", new BigDecimal("45321.50"), TipoDeMovimiento.GASTO));

        SolicitudAlProveedor enviada = proveedor.recibidas().getFirst();
        assertThat(enviada.descripcion()).isEqualTo("Pago a [correo] [teléfono] cc [número]");
        assertThat(enviada.comercio()).isEqualTo("Juan [teléfono]");
        assertThat(enviada.importeAproximado()).isEqualByComparingTo("45000");
        assertThat(enviada.toString())
                .doesNotContain("juan@mail.com", "3001234567", "1023456789", "315 987 6543", "900123456",
                        "45321.50", ana.toString());
    }

    @Test
    void solo_viajan_las_categorias_del_usuario_del_mismo_tipo() {
        consentimiento.autorizar(ana);

        sugerir.sugerir(ana, gasto("Medicamentos", null));

        assertThat(proveedor.recibidas().getFirst().candidatas())
                .extracting(CategoriaCandidata::id).containsExactlyInAnyOrder(transporte, salud);
    }

    // ---------- Cuota diaria ----------

    @Test
    void la_solicitud_31_del_dia_no_llega_al_proveedor() {
        consentimiento.autorizar(ana);

        List<Sugerencia> resultados = IntStream.rangeClosed(1, 31)
                .mapToObj(i -> sugerir.sugerir(ana, gasto("Compra " + i, null)))
                .toList();

        assertThat(resultados.subList(0, 30)).allMatch(s -> s.origen() == OrigenDeSugerencia.IA);
        assertThat(resultados.get(30)).isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.CUOTA_AGOTADA));
        assertThat(proveedor.llamadas()).isEqualTo(30);
        assertThat(cuota.usados(ana, HOY_EN_BOGOTA)).isEqualTo(30);
    }

    @Test
    void la_cuota_se_reinicia_cuando_empieza_el_dia_siguiente_en_bogota() {
        consentimiento.autorizar(ana);
        SugerirCategorias conCuotaDeUno = casoDeUso(1, AHORA);
        SugerirCategorias dosHorasDespues = casoDeUso(1, AHORA.plus(Duration.ofHours(2)));

        assertThat(conCuotaDeUno.sugerir(ana, gasto("Compra 1", null)).origen()).isEqualTo(OrigenDeSugerencia.IA);
        assertThat(conCuotaDeUno.sugerir(ana, gasto("Compra 2", null)).motivo())
                .isEqualTo(MotivoDeSugerencia.CUOTA_AGOTADA);
        assertThat(dosHorasDespues.sugerir(ana, gasto("Compra 3", null)).origen()).isEqualTo(OrigenDeSugerencia.IA);
        assertThat(cuota.usados(ana, HOY_EN_BOGOTA.plusDays(1))).isEqualTo(1);
    }

    @Test
    void las_sugerencias_resueltas_por_regla_no_gastan_cuota() {
        reglas.agregar(ana, "Uber", transporte);
        consentimiento.autorizar(ana);
        SugerirCategorias conCuotaDeUno = casoDeUso(1, AHORA);

        for (int i = 0; i < 5; i++) {
            conCuotaDeUno.sugerir(ana, gasto("Viaje " + i, "Uber"));
        }

        assertThat(conCuotaDeUno.sugerir(ana, gasto("Medicamentos", null)).origen())
                .isEqualTo(OrigenDeSugerencia.IA);
    }

    @Test
    void la_cuota_es_de_cada_usuario() {
        consentimiento.autorizar(ana);
        consentimiento.autorizar(luis);
        catalogo.agregar(luis, TipoDeMovimiento.GASTO, "Hogar");
        SugerirCategorias conCuotaDeUno = casoDeUso(1, AHORA);

        conCuotaDeUno.sugerir(ana, gasto("Compra", null));

        assertThat(conCuotaDeUno.sugerir(luis, gasto("Compra", null)).origen()).isEqualTo(OrigenDeSugerencia.IA);
    }

    @Test
    void diez_hilos_simultaneos_sobre_una_cuota_de_cinco_dejan_pasar_exactamente_cinco() {
        consentimiento.autorizar(ana);
        SugerirCategorias conCuotaDeCinco = casoDeUso(5, AHORA);
        List<Sugerencia> resultados = Collections.synchronizedList(new ArrayList<>());

        EnParalelo.Resultado resultado = EnParalelo.ejecutar(10,
                () -> resultados.add(conCuotaDeCinco.sugerir(ana, gasto("Compra", null))));

        assertThat(resultado.errores()).isEmpty();
        assertThat(resultados).filteredOn(s -> s.origen() == OrigenDeSugerencia.IA).hasSize(5);
        assertThat(resultados).filteredOn(s -> s.motivo() == MotivoDeSugerencia.CUOTA_AGOTADA).hasSize(5);
        assertThat(proveedor.llamadas()).isEqualTo(5);
    }

    // ---------- Respuestas del proveedor ----------

    @Test
    void una_categoria_que_no_es_candidata_se_descarta() {
        consentimiento.autorizar(ana);
        proveedor.responder(s -> Optional.of(new RespuestaDelProveedor(UUID.randomUUID(), new BigDecimal("0.99"))));

        Sugerencia sugerencia = sugerir.sugerir(ana, gasto("Medicamentos", null));

        assertThat(sugerencia).isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.RESPUESTA_DESCARTADA));
    }

    @Test
    void una_categoria_de_otro_tipo_se_descarta() {
        consentimiento.autorizar(ana);
        proveedor.responder(s -> Optional.of(new RespuestaDelProveedor(salario, new BigDecimal("0.99"))));

        Sugerencia sugerencia = sugerir.sugerir(ana, gasto("Medicamentos", null));

        assertThat(sugerencia).isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.RESPUESTA_DESCARTADA));
    }

    @Test
    void sin_respuesta_del_proveedor_no_hay_sugerencia() {
        consentimiento.autorizar(ana);
        proveedor.responder(s -> Optional.empty());

        assertThat(sugerir.sugerir(ana, gasto("Medicamentos", null)))
                .isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.SIN_RESPUESTA_DEL_PROVEEDOR));
    }

    @Test
    void si_el_proveedor_falla_no_hay_sugerencia_y_no_se_propaga_el_error() {
        consentimiento.autorizar(ana);
        proveedor.responder(s -> {
            throw new IllegalStateException("Proveedor caído");
        });

        assertThat(sugerir.sugerir(ana, gasto("Medicamentos", null)))
                .isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.FALLO_DEL_PROVEEDOR));
    }

    @Test
    void si_el_proveedor_tarda_demasiado_se_responde_sin_sugerencia_a_tiempo() {
        consentimiento.autorizar(ana);
        proveedor.responder(s -> {
            dormir(Duration.ofSeconds(5));
            return Optional.of(new RespuestaDelProveedor(salud, BigDecimal.ONE));
        });

        long inicio = System.nanoTime();
        Sugerencia sugerencia = sugerir.sugerir(ana, gasto("Medicamentos", null));
        Duration transcurrido = Duration.ofNanos(System.nanoTime() - inicio);

        assertThat(sugerencia).isEqualTo(Sugerencia.ninguna(MotivoDeSugerencia.FALLO_DEL_PROVEEDOR));
        assertThat(transcurrido).isLessThan(Duration.ofSeconds(2));
    }

    // ---------- Aislamiento entre usuarios ----------

    @Test
    void las_categorias_y_comercios_de_otro_usuario_no_cuentan() {
        UUID transporteDeLuis = catalogo.agregar(luis, TipoDeMovimiento.GASTO, "Movilidad");
        reglas.agregar(luis, "Uber", transporteDeLuis);
        consentimiento.autorizar(ana);

        Sugerencia sugerencia = sugerir.sugerir(ana, gasto("Viaje", "Uber"));

        assertThat(sugerencia.origen()).isEqualTo(OrigenDeSugerencia.IA);
        assertThat(proveedor.recibidas().getFirst().candidatas())
                .extracting(CategoriaCandidata::id)
                .containsExactlyInAnyOrder(transporte, salud)
                .doesNotContain(transporteDeLuis);
    }

    @Test
    void la_categoria_de_otro_usuario_devuelta_por_el_proveedor_se_descarta() {
        UUID deLuis = catalogo.agregar(luis, TipoDeMovimiento.GASTO, "Hogar");
        consentimiento.autorizar(ana);
        proveedor.responder(s -> Optional.of(new RespuestaDelProveedor(deLuis, new BigDecimal("0.90"))));

        assertThat(sugerir.sugerir(ana, gasto("Arreglo del hogar", null)).motivo())
                .isEqualTo(MotivoDeSugerencia.RESPUESTA_DESCARTADA);
    }

    // ---------- Lote ----------

    @Test
    void un_lote_de_cincuenta_elementos_devuelve_cincuenta_resultados_en_el_mismo_orden() {
        consentimiento.autorizar(ana);
        SugerirCategorias conCuotaAmplia = casoDeUso(100, AHORA);
        List<ElementoAClasificar> elementos = IntStream.rangeClosed(1, 50)
                .mapToObj(i -> new ElementoAClasificar("linea-" + i, gasto("Producto " + i, null)))
                .toList();

        List<SugerenciaDeElemento> resultados = conCuotaAmplia.sugerirEnLote(ana, elementos);

        assertThat(resultados).extracting(SugerenciaDeElemento::clave)
                .containsExactlyElementsOf(elementos.stream().map(ElementoAClasificar::clave).toList());
        assertThat(resultados).allMatch(r -> r.sugerencia().origen() == OrigenDeSugerencia.IA);
    }

    @Test
    void un_lote_de_cincuenta_y_uno_o_vacio_se_rechaza_sin_consultar_nada() {
        consentimiento.autorizar(ana);
        List<ElementoAClasificar> cincuentaYUno = IntStream.rangeClosed(1, 51)
                .mapToObj(i -> new ElementoAClasificar("l" + i, gasto("Producto", null)))
                .toList();

        assertThatThrownBy(() -> sugerir.sugerirEnLote(ana, cincuentaYUno))
                .isInstanceOf(LoteDeSugerenciasInvalido.class);
        assertThatThrownBy(() -> sugerir.sugerirEnLote(ana, List.of()))
                .isInstanceOf(LoteDeSugerenciasInvalido.class);
        assertThat(proveedor.llamadas()).isZero();
    }

    @Test
    void un_lote_mezcla_reglas_ia_y_ninguna() {
        reglas.agregar(ana, "Uber", transporte);
        consentimiento.autorizar(ana);
        proveedor.responder(s -> s.descripcion().contains("Medicamentos")
                ? Optional.of(new RespuestaDelProveedor(salud, new BigDecimal("0.85")))
                : Optional.empty());

        List<SugerenciaDeElemento> resultados = sugerir.sugerirEnLote(ana, List.of(
                new ElementoAClasificar("a", gasto("Viaje", "Uber")),
                new ElementoAClasificar("b", gasto("Medicamentos", null)),
                new ElementoAClasificar("c", gasto("Cosa rara", null))));

        assertThat(resultados).containsExactly(
                new SugerenciaDeElemento("a", Sugerencia.porReglaDeUsuario(transporte)),
                new SugerenciaDeElemento("b", Sugerencia.porIa(salud, new BigDecimal("0.85"))),
                new SugerenciaDeElemento("c", Sugerencia.ninguna(MotivoDeSugerencia.SIN_RESPUESTA_DEL_PROVEEDOR)));
        assertThat(proveedor.llamadas()).isEqualTo(2);
        assertThat(consentimiento.consultas()).isEqualTo(1);
    }

    @Test
    void en_un_lote_los_que_caben_en_la_cuota_se_clasifican_y_el_resto_queda_sin_sugerencia() {
        reglas.agregar(ana, "Uber", transporte);
        consentimiento.autorizar(ana);
        SugerirCategorias conCuotaDeDos = casoDeUso(2, AHORA);

        List<SugerenciaDeElemento> resultados = conCuotaDeDos.sugerirEnLote(ana, List.of(
                new ElementoAClasificar("1", gasto("Producto 1", null)),
                new ElementoAClasificar("2", gasto("Viaje", "Uber")),
                new ElementoAClasificar("3", gasto("Producto 3", null)),
                new ElementoAClasificar("4", gasto("Producto 4", null))));

        assertThat(resultados).extracting(r -> r.sugerencia().motivo()).containsExactly(
                MotivoDeSugerencia.RESPUESTA_DEL_PROVEEDOR,
                MotivoDeSugerencia.REGLA_DE_COMERCIO,
                MotivoDeSugerencia.RESPUESTA_DEL_PROVEEDOR,
                MotivoDeSugerencia.CUOTA_AGOTADA);
        assertThat(proveedor.llamadas()).isEqualTo(2);
    }

    @Test
    void en_un_lote_un_proveedor_lento_no_bloquea_mas_que_el_tiempo_maximo() {
        consentimiento.autorizar(ana);
        proveedor.responder(s -> {
            dormir(Duration.ofSeconds(5));
            return Optional.empty();
        });
        List<ElementoAClasificar> elementos = IntStream.rangeClosed(1, 10)
                .mapToObj(i -> new ElementoAClasificar("l" + i, gasto("Producto " + i, null)))
                .toList();

        long inicio = System.nanoTime();
        List<SugerenciaDeElemento> resultados = sugerir.sugerirEnLote(ana, elementos);
        Duration transcurrido = Duration.ofNanos(System.nanoTime() - inicio);

        assertThat(resultados).allMatch(r -> r.sugerencia().motivo() == MotivoDeSugerencia.FALLO_DEL_PROVEEDOR);
        assertThat(transcurrido).isLessThan(Duration.ofSeconds(2));
    }

    // ---------- Configuración ----------

    @Test
    void los_limites_deben_ser_validos() {
        assertThatThrownBy(() -> new LimitesDeIa(-1, TIEMPO_MAXIMO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LimitesDeIa(30, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }

    private SugerirCategorias casoDeUso(int cuotaDiaria, Instant ahora) {
        return new SugerirCategorias(catalogo, reglas, consentimiento, cuota, proveedor,
                new LimitesDeIa(cuotaDiaria, TIEMPO_MAXIMO), Clock.fixed(ahora, ZoneOffset.UTC));
    }

    private static ConsultaDeSugerencia gasto(String descripcion, String comercio) {
        return new ConsultaDeSugerencia(descripcion, comercio, null, new BigDecimal("25000"), TipoDeMovimiento.GASTO);
    }

    private static ConsultaDeSugerencia ingreso(String descripcion, String comercio) {
        return new ConsultaDeSugerencia(descripcion, comercio, null, new BigDecimal("4500000"),
                TipoDeMovimiento.INGRESO);
    }

    private static void dormir(Duration duracion) {
        try {
            Thread.sleep(duracion);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }
}
