package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ComercioNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.EstadoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.movimientos.puertos.FiltroDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.PaginaDeMovimientos;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;
import com.smartkash.finanzas.movimientos.puertos.TotalDelMes;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositorios en memoria para probar los casos de uso de movimientos sin base de datos.
 * Cada fila se guarda junto a su dueño para comprobar el aislamiento entre usuarios.
 */
final class EnMemoria {

    private EnMemoria() {
    }

    /** Categorías por dueño. */
    static final class Categorias implements RepositorioCategorias {

        private final Map<UUID, UUID> duenos = new HashMap<>();
        private final Map<UUID, Categoria> filas = new HashMap<>();

        UUID agregar(UUID usuario, TipoDeCategoria tipo, String nombre) {
            Categoria categoria = new Categoria(UUID.randomUUID(), tipo, nombre, 0L);
            filas.put(categoria.id(), categoria);
            duenos.put(categoria.id(), usuario);
            return categoria.id();
        }

        @Override
        public void sembrarSiFalta(UUID usuarioId, List<Categoria> iniciales) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Categoria> listar(UUID usuarioId) {
            return filas.values().stream().filter(c -> usuarioId.equals(duenos.get(c.id()))).toList();
        }

        @Override
        public Optional<Categoria> buscar(UUID usuarioId, UUID categoriaId) {
            return usuarioId.equals(duenos.get(categoriaId)) ? Optional.of(filas.get(categoriaId)) : Optional.empty();
        }

        @Override
        public boolean existeNombre(UUID usuarioId, TipoDeCategoria tipo, String nombre, UUID excepto) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Categoria guardar(UUID usuarioId, Categoria categoria) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Categoria actualizar(UUID usuarioId, Categoria categoria) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean enUso(UUID usuarioId, UUID categoriaId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean eliminar(UUID usuarioId, UUID categoriaId) {
            throw new UnsupportedOperationException();
        }
    }

    /** Comercios por dueño; el nombre es único sin distinguir mayúsculas, como en la base. */
    static final class Comercios implements RepositorioComercios {

        private final Map<UUID, UUID> duenos = new HashMap<>();
        private final Map<UUID, Comercio> filas = new HashMap<>();
        /** Si se activa, el siguiente guardar falla como si otra petición se hubiera adelantado. */
        Comercio adelantarse;

        Comercio agregar(UUID usuario, String nombre, UUID categoria) {
            Comercio comercio = new Comercio(UUID.randomUUID(), nombre, categoria, 0L);
            filas.put(comercio.id(), comercio);
            duenos.put(comercio.id(), usuario);
            return comercio;
        }

        int cantidad(UUID usuario) {
            return listar(usuario, null).size();
        }

        @Override
        public List<Comercio> listar(UUID usuarioId, String texto) {
            return filas.values().stream()
                    .filter(c -> usuarioId.equals(duenos.get(c.id())))
                    .filter(c -> texto == null || c.nombre().toLowerCase(Locale.ROOT).contains(texto.toLowerCase(Locale.ROOT)))
                    .toList();
        }

        @Override
        public Optional<Comercio> buscar(UUID usuarioId, UUID comercioId) {
            return usuarioId.equals(duenos.get(comercioId)) ? Optional.of(filas.get(comercioId)) : Optional.empty();
        }

        @Override
        public Optional<Comercio> buscarPorNombre(UUID usuarioId, String nombre) {
            return listar(usuarioId, null).stream().filter(c -> c.nombre().equalsIgnoreCase(nombre.strip())).findFirst();
        }

        @Override
        public Comercio guardar(UUID usuarioId, Comercio comercio) {
            if (adelantarse != null) {
                filas.put(adelantarse.id(), adelantarse);
                duenos.put(adelantarse.id(), usuarioId);
                adelantarse = null;
                throw ConflictoDeComercio.nombreRepetido();
            }
            if (buscarPorNombre(usuarioId, comercio.nombre()).isPresent()) {
                throw ConflictoDeComercio.nombreRepetido();
            }
            filas.put(comercio.id(), comercio);
            duenos.put(comercio.id(), usuarioId);
            return comercio;
        }

        @Override
        public Comercio actualizar(UUID usuarioId, Comercio comercio) {
            Comercio actual = buscar(usuarioId, comercio.id()).orElseThrow(ComercioNoEncontrado::new);
            if (actual.version() != comercio.version()) {
                throw ConflictoDeComercio.versionDesactualizada();
            }
            Comercio guardado = new Comercio(comercio.id(), comercio.nombre(), comercio.categoriaId(), comercio.version() + 1);
            filas.put(guardado.id(), guardado);
            return guardado;
        }
    }

    /** Movimientos por dueño. */
    static final class Movimientos implements RepositorioMovimientos {

        private final Map<UUID, UUID> duenos = new HashMap<>();
        private final Map<UUID, Movimiento> filas = new HashMap<>();
        FiltroDeMovimientos ultimoFiltro;

        Movimiento agregar(UUID usuario, Movimiento movimiento) {
            return guardar(usuario, movimiento);
        }

        int cantidad(UUID usuario) {
            return (int) duenos.values().stream().filter(usuario::equals).count();
        }

        @Override
        public Movimiento guardar(UUID usuarioId, Movimiento movimiento) {
            filas.put(movimiento.id(), movimiento);
            duenos.put(movimiento.id(), usuarioId);
            return movimiento;
        }

        @Override
        public Optional<Movimiento> buscar(UUID usuarioId, UUID movimientoId) {
            return usuarioId.equals(duenos.get(movimientoId)) ? Optional.of(filas.get(movimientoId)) : Optional.empty();
        }

        @Override
        public PaginaDeMovimientos buscar(UUID usuarioId, FiltroDeMovimientos filtro, int pagina, int tamano) {
            ultimoFiltro = filtro;
            List<Movimiento> propios = new ArrayList<>(filas.values().stream()
                    .filter(m -> usuarioId.equals(duenos.get(m.id())))
                    .sorted(Comparator.comparing(Movimiento::fecha).reversed())
                    .toList());
            int desde = Math.min(pagina * tamano, propios.size());
            int hasta = Math.min(desde + tamano, propios.size());
            return new PaginaDeMovimientos(propios.subList(desde, hasta), pagina, tamano, propios.size());
        }

        @Override
        public Movimiento actualizar(UUID usuarioId, Movimiento movimiento) {
            Movimiento actual = buscar(usuarioId, movimiento.id()).orElseThrow(MovimientoNoEncontrado::new);
            if (actual.version() != movimiento.version()) {
                throw ConflictoDeMovimiento.versionDesactualizada();
            }
            Movimiento guardado = new Movimiento(movimiento.id(), movimiento.tipo(), movimiento.importe(),
                    movimiento.fecha(), movimiento.categoriaId(), movimiento.comercioId(), movimiento.comercio(),
                    movimiento.descripcion(), movimiento.notas(), movimiento.estado(), movimiento.motivoAnulacion(),
                    movimiento.origen(), movimiento.lineas(), movimiento.creadoEn(), movimiento.version() + 1);
            filas.put(guardado.id(), guardado);
            return guardado;
        }

        @Override
        public boolean eliminar(UUID usuarioId, UUID movimientoId) {
            if (buscar(usuarioId, movimientoId).isEmpty()) {
                return false;
            }
            filas.remove(movimientoId);
            duenos.remove(movimientoId);
            return true;
        }

        @Override
        public Map<UUID, TotalDelMes> totalesPorComercio(UUID usuarioId, YearMonth mes) {
            Map<UUID, TotalDelMes> totales = new HashMap<>();
            filas.values().stream()
                    .filter(m -> usuarioId.equals(duenos.get(m.id())))
                    .filter(m -> m.tipo() == TipoDeMovimiento.GASTO && m.estado() == EstadoDeMovimiento.EFECTIVO)
                    .filter(m -> YearMonth.from(m.fecha()).equals(mes))
                    .forEach(m -> totales.merge(m.comercioId(), new TotalDelMes(m.importe(), 1),
                            (a, b) -> new TotalDelMes(a.total().add(b.total()),
                                    a.numeroMovimientos() + b.numeroMovimientos())));
            return totales;
        }
    }
}
