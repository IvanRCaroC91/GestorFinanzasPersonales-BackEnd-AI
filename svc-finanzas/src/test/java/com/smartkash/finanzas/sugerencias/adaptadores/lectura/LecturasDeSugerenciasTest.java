package com.smartkash.finanzas.sugerencias.adaptadores.lectura;

import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.LecturaDeCategorias;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.puertos.LecturaDeComercios;
import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de los adaptadores que leen categorías y comercios para las sugerencias, con puertos
 * de lectura falsos escritos como lambdas.
 */
class LecturasDeSugerenciasTest {

    private final UUID ana = UUID.randomUUID();
    private final UUID luis = UUID.randomUUID();

    private final Categoria transporte = categoria(TipoDeCategoria.GASTO, "Transporte");
    private final Categoria mercado = categoria(TipoDeCategoria.GASTO, "Mercado");
    private final Categoria salario = categoria(TipoDeCategoria.INGRESO, "Salario");

    @Test
    void el_catalogo_devuelve_solo_las_categorias_del_tipo_pedido_ordenadas_por_nombre() {
        LecturaDeCategorias lectura = usuario -> usuario.equals(ana) ? List.of(transporte, salario, mercado) : List.of();
        CatalogoDeCategoriasDelUsuario catalogo = new CatalogoDeCategoriasDelUsuario(lectura);

        assertThat(catalogo.candidatas(ana, TipoDeMovimiento.GASTO)).containsExactly(
                new CategoriaCandidata(mercado.id(), "Mercado"),
                new CategoriaCandidata(transporte.id(), "Transporte"));
        assertThat(catalogo.candidatas(ana, TipoDeMovimiento.INGRESO)).containsExactly(
                new CategoriaCandidata(salario.id(), "Salario"));
    }

    @Test
    void el_catalogo_de_otro_usuario_no_incluye_categorias_ajenas() {
        LecturaDeCategorias lectura = usuario -> usuario.equals(ana) ? List.of(transporte) : List.of();
        CatalogoDeCategoriasDelUsuario catalogo = new CatalogoDeCategoriasDelUsuario(lectura);

        assertThat(catalogo.candidatas(luis, TipoDeMovimiento.GASTO)).isEmpty();
    }

    @Test
    void la_regla_es_la_categoria_por_defecto_del_comercio_del_usuario() {
        Comercio uber = new Comercio(UUID.randomUUID(), "Uber", transporte.id(), 0);
        LecturaDeComercios lectura = (usuario, nombre) ->
                usuario.equals(ana) && nombre.equals("Uber") ? Optional.of(uber) : Optional.empty();
        ReglasDeComercioDelUsuario reglas = new ReglasDeComercioDelUsuario(lectura);

        assertThat(reglas.categoriaPorDefecto(ana, "Uber")).contains(transporte.id());
        assertThat(reglas.categoriaPorDefecto(luis, "Uber")).isEmpty();
        assertThat(reglas.categoriaPorDefecto(ana, "Didi")).isEmpty();
    }

    private static Categoria categoria(TipoDeCategoria tipo, String nombre) {
        return new Categoria(UUID.randomUUID(), tipo, nombre, null, null, 0);
    }
}
