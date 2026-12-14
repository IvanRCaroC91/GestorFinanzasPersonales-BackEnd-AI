package com.smartkash.asistente.clasificacion.aplicacion;

import com.smartkash.asistente.clasificacion.dominio.CategoriaCandidata;
import com.smartkash.asistente.clasificacion.dominio.ConsultaDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.MotivoDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.OrigenDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.RespuestaDelProveedor;
import com.smartkash.asistente.clasificacion.dominio.ResultadoDeClasificacion;
import com.smartkash.asistente.clasificacion.dominio.SolicitudAlProveedor;
import com.smartkash.asistente.clasificacion.dominio.TipoDeMovimiento;
import com.smartkash.asistente.clasificacion.puertos.ConsultaDeConsentimiento;
import com.smartkash.asistente.clasificacion.puertos.CuotaDeIa;
import com.smartkash.asistente.clasificacion.puertos.ProveedorDeClasificacion;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class ClasificarMovimientoTest {

    private static final UUID USUARIO =
            UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID SALUD = UUID.randomUUID();
    private static final UUID OTRA = UUID.randomUUID();
    private static final LocalDate FECHA = LocalDate.of(2026, 12, 14);
    private static final CategoriaCandidata CATEGORIA = new CategoriaCandidata(SALUD, "Salud");
    private static final ConsultaDeClasificacion CONSULTA = consulta(
            "Medicamentos", "Farmacia", List.of(CATEGORIA));

    @Test
    void sin_consentimiento_no_reserva_cuota_ni_invoca_al_proveedor() {
        Consentimiento consentimiento = new Consentimiento(false);
        Cuota cuota = new Cuota(10);
        Proveedor proveedor = new Proveedor();

        ResultadoDeClasificacion resultado = caso(consentimiento, cuota, proveedor).clasificar(USUARIO, CONSULTA);

        assertThat(resultado.origen()).isEqualTo(OrigenDeClasificacion.NINGUNA);
        assertThat(resultado.motivo()).isEqualTo(MotivoDeClasificacion.SIN_CONSENTIMIENTO);
        assertThat(cuota.llamadas()).isZero();
        assertThat(proveedor.llamadas()).isZero();
    }

    @Test
    void si_falla_la_consulta_de_consentimiento_no_se_invoca_al_proveedor() {
        Consentimiento consentimiento = new Consentimiento(true);
        consentimiento.fallar = true;
        Cuota cuota = new Cuota(10);
        Proveedor proveedor = new Proveedor();

        ResultadoDeClasificacion resultado = caso(consentimiento, cuota, proveedor).clasificar(USUARIO, CONSULTA);

        assertThat(resultado.motivo()).isEqualTo(MotivoDeClasificacion.SIN_CONSENTIMIENTO);
        assertThat(cuota.llamadas()).isZero();
        assertThat(proveedor.llamadas()).isZero();
    }

    @Test
    void sin_categorias_no_consulta_consentimiento_ni_consumo_de_cuota() {
        Consentimiento consentimiento = new Consentimiento(true);
        Cuota cuota = new Cuota(10);
        Proveedor proveedor = new Proveedor();

        ResultadoDeClasificacion resultado = caso(consentimiento, cuota, proveedor).clasificar(
                USUARIO, consulta("Transferencia", null, List.of()));

        assertThat(resultado.motivo()).isEqualTo(MotivoDeClasificacion.SIN_CANDIDATAS);
        assertThat(consentimiento.llamadas()).isZero();
        assertThat(cuota.llamadas()).isZero();
        assertThat(proveedor.llamadas()).isZero();
    }

    @Test
    void con_consentimiento_y_cuota_disponible_devuelve_la_categoria_valida() {
        Consentimiento consentimiento = new Consentimiento(true);
        Cuota cuota = new Cuota(10);
        Proveedor proveedor = new Proveedor();
        proveedor.responder = solicitud -> Optional.of(
                new RespuestaDelProveedor(SALUD, new BigDecimal("0.826")));

        ResultadoDeClasificacion resultado = caso(consentimiento, cuota, proveedor).clasificar(USUARIO, CONSULTA);

        assertThat(resultado.origen()).isEqualTo(OrigenDeClasificacion.IA);
        assertThat(resultado.categoriaId()).isEqualTo(SALUD);
        assertThat(resultado.confianza()).isEqualTo(new BigDecimal("0.83"));
        assertThat(cuota.ultimaFuncion).isEqualTo(ClasificarMovimiento.FUNCION_SUGERENCIA);
        assertThat(cuota.ultimoUsuario).isEqualTo(USUARIO);
        assertThat(cuota.ultimaFecha).isEqualTo(FECHA);
        assertThat(proveedor.llamadas()).isEqualTo(1);
    }

    @Test
    void la_cuota_agotada_evoca_ninguna_sin_invocar_al_proveedor() {
        Consentimiento consentimiento = new Consentimiento(true);
        Cuota cuota = new Cuota(0);
        Proveedor proveedor = new Proveedor();

        ResultadoDeClasificacion resultado = caso(consentimiento, cuota, proveedor).clasificar(USUARIO, CONSULTA);

        assertThat(resultado.origen()).isEqualTo(OrigenDeClasificacion.NINGUNA);
        assertThat(resultado.motivo()).isEqualTo(MotivoDeClasificacion.CUOTA_AGOTADA);
        assertThat(proveedor.llamadas()).isZero();
    }

    @Test
    void la_cuota_se_acumula_por_usuario_y_dia_y_no_supera_el_limite() {
        Consentimiento consentimiento = new Consentimiento(true);
        Cuota cuota = new Cuota(2);
        Proveedor proveedor = new Proveedor();
        ClasificarMovimiento clasificador = caso(consentimiento, cuota, proveedor);

        assertThat(clasificador.clasificar(USUARIO, CONSULTA).origen()).isEqualTo(OrigenDeClasificacion.IA);
        assertThat(clasificador.clasificar(USUARIO, CONSULTA).origen()).isEqualTo(OrigenDeClasificacion.IA);
        assertThat(clasificador.clasificar(USUARIO, CONSULTA).motivo())
                .isEqualTo(MotivoDeClasificacion.CUOTA_AGOTADA);

        assertThat(cuota.usadas(USUARIO, FECHA, ClasificarMovimiento.FUNCION_SUGERENCIA)).isEqualTo(2);
        assertThat(clasificador.clasificar(UUID.randomUUID(), CONSULTA).origen())
                .isEqualTo(OrigenDeClasificacion.IA);
        assertThat(clasificador(consentimiento, cuota, proveedor,
                Clock.fixed(FECHA.plusDays(1).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC))
                .clasificar(USUARIO, CONSULTA).origen()).isEqualTo(OrigenDeClasificacion.IA);
    }

    @Test
    void descarta_una_categoria_que_no_pertenece_a_la_lista_recibida() {
        Consentimiento consentimiento = new Consentimiento(true);
        Proveedor proveedor = new Proveedor();
        proveedor.responder = solicitud -> Optional.of(new RespuestaDelProveedor(OTRA, new BigDecimal("0.99")));

        ResultadoDeClasificacion resultado = caso(consentimiento, new Cuota(10), proveedor)
                .clasificar(USUARIO, CONSULTA);

        assertThat(resultado.origen()).isEqualTo(OrigenDeClasificacion.NINGUNA);
        assertThat(resultado.motivo()).isEqualTo(MotivoDeClasificacion.RESPUESTA_DESCARTADA);
    }

    @Test
    void descarta_una_confianza_fuera_del_rango_permitido() {
        Consentimiento consentimiento = new Consentimiento(true);
        Proveedor proveedor = new Proveedor();
        proveedor.responder = solicitud -> Optional.of(new RespuestaDelProveedor(SALUD, new BigDecimal("1.01")));

        ResultadoDeClasificacion resultado = caso(consentimiento, new Cuota(10), proveedor)
                .clasificar(USUARIO, CONSULTA);

        assertThat(resultado.motivo()).isEqualTo(MotivoDeClasificacion.RESPUESTA_DESCARTADA);
    }

    @Test
    void la_solicitud_al_proveedor_omite_correos_telefonos_numeros_largos_y_el_identificador_del_usuario() {
        Consentimiento consentimiento = new Consentimiento(true);
        Proveedor proveedor = new Proveedor();
        ConsultaDeClasificacion consulta = consulta(
                "Pago a ana.perez@correo.test, celular 300 123 4567, cuenta 1020304050, usuario " + USUARIO,
                "Tienda 3109876543",
                List.of(new CategoriaCandidata(SALUD, "Salud 3001234567")));

        caso(consentimiento, new Cuota(10), proveedor).clasificar(USUARIO, consulta);

        SolicitudAlProveedor enviada = proveedor.solicitudes.getFirst();
        String textos = enviada.descripcion() + " " + enviada.comercio() + " "
                + enviada.candidatas().getFirst().nombre();
        assertThat(textos).contains("[correo]", "[teléfono]", "[número]");
        assertThat(textos).doesNotContain("@", "ana.perez", "300 123 4567", "3109876543",
                "1020304050", USUARIO.toString());
        assertThat(enviada.candidatas()).extracting(CategoriaCandidata::id).containsExactly(SALUD);
    }

    @Test
    void ante_error_o_respuesta_vacia_del_proveedor_responde_sin_categoria() {
        Consentimiento consentimiento = new Consentimiento(true);
        Cuota cuota = new Cuota(10);
        Proveedor proveedor = new Proveedor();
        proveedor.responder = solicitud -> Optional.empty();

        assertThat(caso(consentimiento, cuota, proveedor).clasificar(USUARIO, CONSULTA).motivo())
                .isEqualTo(MotivoDeClasificacion.SIN_RESPUESTA_DEL_PROVEEDOR);

        proveedor.responder = solicitud -> {
            throw new IllegalStateException("fallo simulado");
        };
        assertThat(caso(consentimiento, cuota, proveedor).clasificar(USUARIO, CONSULTA).motivo())
                .isEqualTo(MotivoDeClasificacion.FALLO_DEL_PROVEEDOR);
    }

    @Test
    void ante_timeout_del_proveedor_responde_sin_esperar_a_que_este_termine() {
        Consentimiento consentimiento = new Consentimiento(true);
        Proveedor proveedor = new Proveedor();
        proveedor.responder = solicitud -> {
            try {
                Thread.sleep(5_000);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
            return Optional.of(new RespuestaDelProveedor(SALUD, BigDecimal.ONE));
        };
        ClasificarMovimiento clasificador = clasificador(consentimiento, new Cuota(10), proveedor,
                Clock.fixed(FECHA.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

        long inicio = System.nanoTime();
        ResultadoDeClasificacion resultado = clasificador.clasificar(USUARIO, CONSULTA);

        assertThat(resultado.motivo()).isEqualTo(MotivoDeClasificacion.FALLO_DEL_PROVEEDOR);
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(2));
    }

    private static ClasificarMovimiento caso(Consentimiento consentimiento, Cuota cuota, Proveedor proveedor) {
        return clasificador(consentimiento, cuota, proveedor,
                Clock.fixed(FECHA.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    }

    private static ClasificarMovimiento clasificador(Consentimiento consentimiento, Cuota cuota,
                                                      Proveedor proveedor, Clock reloj) {
        return new ClasificarMovimiento(consentimiento, cuota, proveedor,
                new LimitesDeIa(10, Duration.ofMillis(150)), reloj);
    }

    private static ConsultaDeClasificacion consulta(String descripcion, String comercio,
                                                     List<CategoriaCandidata> categorias) {
        return new ConsultaDeClasificacion(descripcion, comercio, new BigDecimal("45321.50"),
                TipoDeMovimiento.GASTO, categorias);
    }

    private static final class Consentimiento implements ConsultaDeConsentimiento {
        private final boolean autorizado;
        private final AtomicInteger llamadas = new AtomicInteger();
        private boolean fallar;

        private Consentimiento(boolean autorizado) {
            this.autorizado = autorizado;
        }

        @Override
        public boolean usoDeIaAutorizado(UUID usuarioId) {
            llamadas.incrementAndGet();
            if (fallar) {
                throw new IllegalStateException("fallo simulado");
            }
            return autorizado;
        }

        private int llamadas() {
            return llamadas.get();
        }
    }

    private static final class Cuota implements CuotaDeIa {
        private final int limiteConcedido;
        private final Map<Reserva, Integer> reservas = new HashMap<>();
        private int llamadas;
        private volatile String ultimaFuncion;
        private volatile UUID ultimoUsuario;
        private volatile LocalDate ultimaFecha;

        private Cuota(int limiteConcedido) {
            this.limiteConcedido = limiteConcedido;
        }

        @Override
        public synchronized int reservar(UUID usuarioId, LocalDate fecha, String funcion, int solicitadas, int limite) {
            ultimaFuncion = funcion;
            ultimoUsuario = usuarioId;
            ultimaFecha = fecha;
            llamadas++;
            Reserva reserva = new Reserva(usuarioId, fecha, funcion);
            int usadas = reservas.getOrDefault(reserva, 0);
            int restantes = Math.max(0, Math.min(limiteConcedido, limite) - usadas);
            int concedidas = Math.min(solicitadas, restantes);
            reservas.put(reserva, usadas + concedidas);
            return concedidas;
        }

        private synchronized int llamadas() {
            return llamadas;
        }

        private synchronized int usadas(UUID usuarioId, LocalDate fecha, String funcion) {
            return reservas.getOrDefault(new Reserva(usuarioId, fecha, funcion), 0);
        }

        private record Reserva(UUID usuarioId, LocalDate fecha, String funcion) {
        }
    }

    private static final class Proveedor implements ProveedorDeClasificacion {
        private final AtomicInteger contador = new AtomicInteger();
        private final List<SolicitudAlProveedor> solicitudes = new CopyOnWriteArrayList<>();
        private volatile Function<SolicitudAlProveedor, Optional<RespuestaDelProveedor>> responder =
                solicitud -> Optional.of(new RespuestaDelProveedor(
                        solicitud.candidatas().getFirst().id(), new BigDecimal("0.80")));

        @Override
        public Optional<RespuestaDelProveedor> clasificar(SolicitudAlProveedor solicitud) {
            contador.incrementAndGet();
            solicitudes.add(solicitud);
            return responder.apply(solicitud);
        }

        private int llamadas() {
            return contador.get();
        }
    }
}
