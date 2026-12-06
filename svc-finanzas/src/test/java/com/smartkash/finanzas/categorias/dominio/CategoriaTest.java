package com.smartkash.finanzas.categorias.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reglas de la categoría: nombre, color (#RRGGBB) e ícono opcionales y copias inmutables.
 */
class CategoriaTest {

    private static final UUID ID = UUID.randomUUID();

    @Test
    void guarda_color_e_icono_tal_cual() {
        Categoria categoria = new Categoria(ID, TipoDeCategoria.GASTO, "Mascotas", "#fdd835", "dog", 0L);

        assertThat(categoria.color()).isEqualTo("#fdd835");
        assertThat(categoria.icono()).isEqualTo("dog");
    }

    @Test
    void color_e_icono_son_opcionales() {
        Categoria categoria = new Categoria(ID, TipoDeCategoria.GASTO, "Viajes", null, null, 0L);

        assertThat(categoria.color()).isNull();
        assertThat(categoria.icono()).isNull();
        assertThat(new Categoria(ID, TipoDeCategoria.GASTO, "Viajes", 0L)).isEqualTo(categoria);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "rojo", "#12345", "#1234567", "#GGGGGG", "FDD835", " #FDD835"})
    void rechaza_un_color_que_no_es_rrggbb(String color) {
        assertThatThrownBy(() -> new Categoria(ID, TipoDeCategoria.GASTO, "Viajes", color, null, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El color debe tener el formato #RRGGBB");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "perro feliz", "<script>", "icono.svg",
            "abcdefghijabcdefghijabcdefghija"})
    void rechaza_un_icono_vacio_largo_o_con_caracteres_no_admitidos(String icono) {
        assertThatThrownBy(() -> new Categoria(ID, TipoDeCategoria.GASTO, "Viajes", null, icono, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El ícono debe tener entre 1 y 30 letras, números, guiones o guiones bajos");
    }

    @Test
    void admite_iconos_de_distintas_bibliotecas_y_quita_espacios_sobrantes() {
        assertThat(new Categoria(ID, TipoDeCategoria.GASTO, "A", null, "shopping-cart", 0L).icono())
                .isEqualTo("shopping-cart");
        assertThat(new Categoria(ID, TipoDeCategoria.GASTO, "A", null, "shopping_cart", 0L).icono())
                .isEqualTo("shopping_cart");
        assertThat(new Categoria(ID, TipoDeCategoria.GASTO, "A", null, " ShoppingCart ", 0L).icono())
                .isEqualTo("ShoppingCart");
    }

    @Test
    void las_copias_cambian_solo_su_campo() {
        Categoria original = new Categoria(ID, TipoDeCategoria.GASTO, "Viajes", "#000000", "plane", 3L);

        assertThat(original.renombrar("Vacaciones"))
                .isEqualTo(new Categoria(ID, TipoDeCategoria.GASTO, "Vacaciones", "#000000", "plane", 3L));
        assertThat(original.conColor("#FFFFFF"))
                .isEqualTo(new Categoria(ID, TipoDeCategoria.GASTO, "Viajes", "#FFFFFF", "plane", 3L));
        assertThat(original.conIcono("bus"))
                .isEqualTo(new Categoria(ID, TipoDeCategoria.GASTO, "Viajes", "#000000", "bus", 3L));
        assertThat(original.color()).isEqualTo("#000000");
    }

    @Test
    void las_categorias_por_defecto_son_trece_y_todas_llevan_color_e_icono() {
        assertThat(CategoriasPorDefecto.nuevas()).hasSize(13)
                .allSatisfy(categoria -> {
                    assertThat(categoria.color()).isNotNull();
                    assertThat(categoria.icono()).isNotNull();
                    assertThat(categoria.version()).isZero();
                });
        assertThat(CategoriasPorDefecto.nuevas()).filteredOn(c -> c.tipo() == TipoDeCategoria.INGRESO).hasSize(3);
    }
}
