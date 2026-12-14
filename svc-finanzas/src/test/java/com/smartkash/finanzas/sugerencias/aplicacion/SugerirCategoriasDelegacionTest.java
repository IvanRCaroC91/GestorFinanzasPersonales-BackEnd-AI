package com.smartkash.finanzas.sugerencias.aplicacion;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.ConsultaDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.ElementoAClasificar;
import com.smartkash.finanzas.sugerencias.dominio.LoteDeSugerenciasInvalido;
import com.smartkash.finanzas.sugerencias.dominio.MotivoDeSugerencia;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.Sugerencia;
import com.smartkash.finanzas.sugerencias.dominio.SugerenciaDeElemento;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.sugerencias.puertos.CatalogoDeCategorias;
import com.smartkash.finanzas.sugerencias.puertos.ClasificadorDeIa;
import com.smartkash.finanzas.sugerencias.puertos.ReglasDeComercio;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SugerirCategoriasDelegacionTest {

    private static final String TOKEN = "token-prueba-del-usuario";
    private static final Duration TIEMPO_MAXIMO = Duration.ofSeconds(2);

    private final UUID usuario = UUID.randomUUID();
    private final UUID otraPersona = UUID.randomUUID();
    private final UUID categoriaGasto = UUID.randomUUID();
    private final UUID categoriaIngreso = UUID.randomUUID();
    private final Catalogo catalogo = new Catalogo();
    private final Reglas reglas = new Reglas();
    private final Clasificador clasificador = new Clasificador();
    private final SugerirCategorias caso = caso(TIEMPO_MAXIMO, () -> TOKEN);

    @Test
    void regla_de_comercio_resuelve_antes_de_llamar_al_asistente() {
        catalogo.agregar(usuario, TipoDeMovimiento.GASTO, categoriaGasto, "Transporte");
        reglas.agregar(usuario, "Uber", categoriaGasto);

        Sugerencia resultado = caso.sugerir(usuario, gasto("Viaje", "  uber "));

        assertThat(resultado).isEqualTo(Sugerencia.porReglaDeUsuario(categoriaGasto));
        assertThat(clasificador.llamadas()).isZero();
    }

    @Test
    void solo_envia_categorias_del_propietario_y_del_tipo_del_movimiento() {
        catalogo.agregar(usuario, TipoDeMovimiento.GASTO, categoriaGasto, "Transporte");
        catalogo.agregar(usuario, TipoDeMovimiento.INGRESO, categoriaIngreso, "Salario");
        catalogo.agregar(otraPersona, TipoDeMovimiento.GASTO, UUID.randomUUID(), "Privada");

        Sugerencia resultado = caso.sugerir(usuario, gasto("Viaje", null));

        assertThat(resultado.categoriaId()).isEqualTo(categoriaGasto);
        assertThat(clasificador.categoriasRecibidas().getFirst())
                .containsExactly(new CategoriaCandidata(categoriaGasto, "Transporte"));
    }

    @Test
    void el_lote_envia_cada_pendiente_en_paralelo_con_el_token_capturado_en_el_hilo_principal_y_conserva_el_orden()
            throws Exception {
        catalogo.agregar(usuario, TipoDeMovimiento.GASTO, categoriaGasto, "Transporte");
        reglas.agregar(usuario, "Uber", categoriaGasto);
        AtomicInteger lecturasToken = new AtomicInteger();
        AtomicReference<Thread> hiloQueLeeToken = new AtomicReference<>();
        CountDownLatch llamadasActivas = new CountDownLatch(2);
        ClasificadorDeIa paralelo = (consulta, categorias, token) -> {
            assertThat(token).isEqualTo(TOKEN);
            llamadasActivas.countDown();
            try {
                assertThat(llamadasActivas.await(1, TimeUnit.SECONDS)).isTrue();
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Se interrumpió la prueba de paralelismo", error);
            }
            return Optional.of(new RespuestaDelProveedor(categoriaGasto, new BigDecimal("0.84")));
        };
        SugerirCategorias casoParalelo = caso(TIEMPO_MAXIMO, () -> {
            hiloQueLeeToken.set(Thread.currentThread());
            lecturasToken.incrementAndGet();
            return TOKEN;
        }, paralelo);

        List<SugerenciaDeElemento> resultados = casoParalelo.sugerirEnLote(usuario, List.of(
                new ElementoAClasificar("uno", gasto("Compra", null)),
                new ElementoAClasificar("dos", gasto("Viaje", "Uber")),
                new ElementoAClasificar("tres", gasto("Otra compra", null))));

        assertThat(lecturasToken).hasValue(1);
        assertThat(hiloQueLeeToken.get()).isSameAs(Thread.currentThread());
        assertThat(resultados).extracting(SugerenciaDeElemento::clave).containsExactly("uno", "dos", "tres");
        assertThat(resultados).extracting(r -> r.sugerencia().origen().name())
                .containsExactly("IA", "REGLA_USUARIO", "IA");
        assertThat(resultados).extracting(r -> r.sugerencia().confianza())
                .containsExactly(new BigDecimal("0.84"), new BigDecimal("1.00"), new BigDecimal("0.84"));
    }

    @Test
    void una_falla_del_asistente_o_una_categoria_ajena_se_convierte_en_ninguna() {
        catalogo.agregar(usuario, TipoDeMovimiento.GASTO, categoriaGasto, "Transporte");
        clasificador.responder((consulta, categorias, token) -> {
            throw new IllegalStateException("error simulado");
        });

        assertThat(caso.sugerir(usuario, gasto("Viaje", null)).motivo())
                .isEqualTo(MotivoDeSugerencia.FALLO_DEL_PROVEEDOR);

        clasificador.responder((consulta, categorias, token) -> Optional.of(
                new RespuestaDelProveedor(UUID.randomUUID(), new BigDecimal("0.9"))));
        assertThat(caso.sugerir(usuario, gasto("Viaje", null)).motivo())
                .isEqualTo(MotivoDeSugerencia.RESPUESTA_DESCARTADA);
    }

    @Test
    void respuesta_vacia_del_asistente_no_interrumpe_el_procesamiento_del_lote() {
        catalogo.agregar(usuario, TipoDeMovimiento.GASTO, categoriaGasto, "Transporte");
        clasificador.responder((consulta, categorias, token) -> Optional.empty());

        List<SugerenciaDeElemento> resultados = caso.sugerirEnLote(usuario, List.of(
                new ElementoAClasificar("uno", gasto("Compra", null)),
                new ElementoAClasificar("dos", gasto("Compra", null))));

        assertThat(resultados).extracting(r -> r.sugerencia().motivo())
                .containsExactly(MotivoDeSugerencia.SIN_RESPUESTA_DEL_PROVEEDOR,
                        MotivoDeSugerencia.SIN_RESPUESTA_DEL_PROVEEDOR);
    }

    @Test
    void tiempo_maximo_aplica_al_lote_completo_y_no_a_cada_llamada() {
        catalogo.agregar(usuario, TipoDeMovimiento.GASTO, categoriaGasto, "Transporte");
        ClasificadorDeIa lento = (consulta, categorias, token) -> {
            try {
                Thread.sleep(2_000);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
            return Optional.empty();
        };
        SugerirCategorias conTiempoLimitado = caso(Duration.ofMillis(120), () -> TOKEN, lento);
        List<ElementoAClasificar> elementos = List.of(
                new ElementoAClasificar("a", gasto("Compra a", null)),
                new ElementoAClasificar("b", gasto("Compra b", null)),
                new ElementoAClasificar("c", gasto("Compra c", null)));

        long inicio = System.nanoTime();
        List<SugerenciaDeElemento> resultados = conTiempoLimitado.sugerirEnLote(usuario, elementos);
        Duration transcurrido = Duration.ofNanos(System.nanoTime() - inicio);

        assertThat(resultados).allMatch(r -> r.sugerencia().motivo() == MotivoDeSugerencia.FALLO_DEL_PROVEEDOR);
        assertThat(transcurrido).isLessThan(Duration.ofSeconds(1));
    }

    @Test
    void sin_categorias_no_lee_token_ni_consulta_al_asistente() {
        SugerirCategorias sinCategorias = caso(TIEMPO_MAXIMO, () -> {
            throw new AssertionError("No debe leerse el token sin categorías candidatas");
        });

        assertThat(sinCategorias.sugerir(usuario, gasto("Compra", null)).motivo())
                .isEqualTo(MotivoDeSugerencia.SIN_CANDIDATAS);
        assertThat(clasificador.llamadas()).isZero();
    }

    @Test
    void lote_vacio_o_mayor_al_maximo_se_rechaza_sin_consultar_al_asistente() {
        assertThatThrownBy(() -> caso.sugerirEnLote(usuario, List.of()))
                .isInstanceOf(LoteDeSugerenciasInvalido.class);
        List<ElementoAClasificar> demasiados = new ArrayList<>();
        for (int i = 0; i <= SugerirCategorias.MAXIMO_POR_LOTE; i++) {
            demasiados.add(new ElementoAClasificar("" + i, gasto("Compra", null)));
        }

        assertThatThrownBy(() -> caso.sugerirEnLote(usuario, demasiados))
                .isInstanceOf(LoteDeSugerenciasInvalido.class);
        assertThat(clasificador.llamadas()).isZero();
    }

    private SugerirCategorias caso(Duration tiempoMaximo, Supplier<String> token) {
        return caso(tiempoMaximo, token, clasificador);
    }

    private SugerirCategorias caso(Duration tiempoMaximo, Supplier<String> token, ClasificadorDeIa destino) {
        return new SugerirCategorias(catalogo, reglas, destino, token, tiempoMaximo);
    }

    private static ConsultaDeSugerencia gasto(String descripcion, String comercio) {
        return new ConsultaDeSugerencia(descripcion, comercio, null, new BigDecimal("25000"), TipoDeMovimiento.GASTO);
    }

    private static final class Catalogo implements CatalogoDeCategorias {
        private record CategoriaDeUsuario(UUID usuario, TipoDeMovimiento tipo, CategoriaCandidata categoria) {
        }

        private final List<CategoriaDeUsuario> categorias = new CopyOnWriteArrayList<>();

        private void agregar(UUID usuario, TipoDeMovimiento tipo, UUID id, String nombre) {
            categorias.add(new CategoriaDeUsuario(usuario, tipo, new CategoriaCandidata(id, nombre)));
        }

        @Override
        public List<CategoriaCandidata> candidatas(UUID usuarioId, TipoDeMovimiento tipo) {
            return categorias.stream().filter(c -> c.usuario().equals(usuarioId) && c.tipo() == tipo)
                    .map(CategoriaDeUsuario::categoria).toList();
        }
    }

    private static final class Reglas implements ReglasDeComercio {
        private final Map<String, UUID> categoriasPorComercio = new ConcurrentHashMap<>();

        private void agregar(UUID usuario, String comercio, UUID categoria) {
            categoriasPorComercio.put(usuario + "|" + comercio.strip().toLowerCase(), categoria);
        }

        @Override
        public Optional<UUID> categoriaPorDefecto(UUID usuarioId, String nombreDeComercio) {
            return Optional.ofNullable(categoriasPorComercio.get(
                    usuarioId + "|" + nombreDeComercio.strip().toLowerCase()));
        }
    }

    private static final class Clasificador implements ClasificadorDeIa {
        private final AtomicInteger llamadas = new AtomicInteger();
        private final List<List<CategoriaCandidata>> categoriasRecibidas = new CopyOnWriteArrayList<>();
        private volatile Invocacion invocacion = (consulta, categorias, token) -> Optional.of(
                new RespuestaDelProveedor(categorias.getFirst().id(), new BigDecimal("0.84")));

        private void responder(Invocacion siguiente) {
            invocacion = siguiente;
        }

        private int llamadas() {
            return llamadas.get();
        }

        private List<List<CategoriaCandidata>> categoriasRecibidas() {
            return List.copyOf(categoriasRecibidas);
        }

        @Override
        public Optional<RespuestaDelProveedor> clasificar(ConsultaDeSugerencia consulta,
                                                           List<CategoriaCandidata> categorias, String token) {
            llamadas.incrementAndGet();
            categoriasRecibidas.add(List.copyOf(categorias));
            return invocacion.clasificar(consulta, categorias, token);
        }
    }

    @FunctionalInterface
    private interface Invocacion {
        Optional<RespuestaDelProveedor> clasificar(ConsultaDeSugerencia consulta,
                                                    List<CategoriaCandidata> categorias, String token);
    }
}
