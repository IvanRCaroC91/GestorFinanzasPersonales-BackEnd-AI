package com.smartkash.finanzas.sugerencias.aplicacion;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.RespuestaDelProveedor;
import com.smartkash.finanzas.sugerencias.dominio.SolicitudAlProveedor;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.sugerencias.puertos.CatalogoDeCategorias;
import com.smartkash.finanzas.sugerencias.puertos.ConsultaDeConsentimiento;
import com.smartkash.finanzas.sugerencias.puertos.CuotaDeIa;
import com.smartkash.finanzas.sugerencias.puertos.ProveedorDeSugerencias;
import com.smartkash.finanzas.sugerencias.puertos.ReglasDeComercio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * Implementaciones en memoria de los puertos de sugerencias, para probar el caso de uso sin base
 * de datos ni proveedor real. Cada dato se guarda con su dueño para comprobar el aislamiento, y
 * el consentimiento, la cuota y el proveedor cuentan cuántas veces se les llamó.
 */
final class Falsos {

    private Falsos() {
    }

    /** Categorías por dueño y tipo. */
    static final class Catalogo implements CatalogoDeCategorias {

        private record Fila(UUID dueno, TipoDeMovimiento tipo, CategoriaCandidata candidata) {
        }

        private final List<Fila> filas = new ArrayList<>();

        UUID agregar(UUID usuario, TipoDeMovimiento tipo, String nombre) {
            CategoriaCandidata candidata = new CategoriaCandidata(UUID.randomUUID(), nombre);
            filas.add(new Fila(usuario, tipo, candidata));
            return candidata.id();
        }

        List<CategoriaCandidata> todas() {
            return filas.stream().map(Fila::candidata).toList();
        }

        @Override
        public List<CategoriaCandidata> candidatas(UUID usuarioId, TipoDeMovimiento tipo) {
            return filas.stream()
                    .filter(f -> f.dueno().equals(usuarioId) && f.tipo() == tipo)
                    .map(Fila::candidata)
                    .toList();
        }
    }

    /** Categoría por defecto de cada comercio, por dueño y nombre sin distinguir mayúsculas. */
    static final class Reglas implements ReglasDeComercio {

        private final Map<String, UUID> categorias = new HashMap<>();

        void agregar(UUID usuario, String comercio, UUID categoria) {
            categorias.put(clave(usuario, comercio), categoria);
        }

        Map<String, UUID> todas() {
            return Map.copyOf(categorias);
        }

        @Override
        public Optional<UUID> categoriaPorDefecto(UUID usuarioId, String nombreDeComercio) {
            return Optional.ofNullable(categorias.get(clave(usuarioId, nombreDeComercio)));
        }

        private static String clave(UUID usuario, String comercio) {
            return usuario + "|" + comercio.strip().toLowerCase(Locale.ROOT);
        }
    }

    /** Usuarios que autorizaron el uso de IA. */
    static final class Consentimiento implements ConsultaDeConsentimiento {

        private final Set<UUID> autorizados = new HashSet<>();
        private final AtomicInteger consultas = new AtomicInteger();
        private boolean fallar;

        void autorizar(UUID usuario) {
            autorizados.add(usuario);
        }

        void fallarSiempre() {
            fallar = true;
        }

        int consultas() {
            return consultas.get();
        }

        @Override
        public boolean usoDeIaAutorizado(UUID usuarioId) {
            consultas.incrementAndGet();
            if (fallar) {
                throw new IllegalStateException("El servicio de consentimientos no responde");
            }
            return autorizados.contains(usuarioId);
        }
    }

    /**
     * Cuota en memoria con el mismo contrato que la de la base de datos: concede como mucho lo que
     * falta para el límite. Es {@code synchronized} para que las pruebas con varios hilos se
     * comporten como el incremento atómico de PostgreSQL.
     */
    static final class Cuota implements CuotaDeIa {

        private final Map<String, Integer> usados = new HashMap<>();

        synchronized int usados(UUID usuario, LocalDate dia) {
            return usados.getOrDefault(usuario + "|" + dia, 0);
        }

        @Override
        public synchronized int reservar(UUID usuarioId, LocalDate dia, int solicitadas, int limite) {
            String clave = usuarioId + "|" + dia;
            int previos = usados.getOrDefault(clave, 0);
            int concedidas = Math.max(0, Math.min(solicitadas, limite - previos));
            usados.put(clave, previos + concedidas);
            return concedidas;
        }
    }

    /**
     * Proveedor que guarda cada solicitud recibida y responde según el comportamiento indicado.
     * Por defecto elige la primera candidata con confianza 0,80.
     */
    static final class Proveedor implements ProveedorDeSugerencias {

        private final AtomicInteger llamadas = new AtomicInteger();
        private final List<SolicitudAlProveedor> recibidas = new CopyOnWriteArrayList<>();
        private volatile Function<SolicitudAlProveedor, Optional<RespuestaDelProveedor>> comportamiento =
                s -> Optional.of(new RespuestaDelProveedor(s.candidatas().getFirst().id(),
                        new BigDecimal("0.80")));

        void responder(Function<SolicitudAlProveedor, Optional<RespuestaDelProveedor>> nuevo) {
            comportamiento = nuevo;
        }

        int llamadas() {
            return llamadas.get();
        }

        List<SolicitudAlProveedor> recibidas() {
            return List.copyOf(recibidas);
        }

        @Override
        public Optional<RespuestaDelProveedor> sugerir(SolicitudAlProveedor solicitud) {
            llamadas.incrementAndGet();
            recibidas.add(solicitud);
            return comportamiento.apply(solicitud);
        }
    }
}
