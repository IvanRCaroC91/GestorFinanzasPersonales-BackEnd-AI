package com.smartkash.asistente.resumenes.dominio;

import com.smartkash.asistente.ia.DepuradorDeTexto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Minimización de datos: el texto que puede viajar al proveedor de IA queda sin correos,
 * teléfonos ni números largos.
 */
class DepuradorDeTextoTest {

    @Test
    void reemplaza_el_correo_y_el_telefono_del_ejemplo_del_analisis() {
        assertThat(DepuradorDeTexto.depurar("Pago a juan@mail.com 3001234567"))
                .isEqualTo("Pago a [correo] [teléfono]");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Transferencia a ana.perez+ahorro@banco.com.co | Transferencia a [correo]",
            "Escribir a MARIA_LOPEZ@Correo.Org mañana     | Escribir a [correo] mañana",
            "Llamar al +57 300 123 4567                   | Llamar al [teléfono]",
            "Llamar al 57-310-555-1234                    | Llamar al [teléfono]",
            "Celular 315.987.6543                         | Celular [teléfono]",
            "Fijo 601 234 5678                            | Fijo [teléfono]",
            "Cédula 1023456789                            | Cédula [número]",
            "Cuenta 0012-3456-7890                        | Cuenta [número]",
            "Tarjeta 4111 1111 1111 1111                  | Tarjeta [número]",
            "Factura 1.234.567                            | Factura [número]"
    })
    void reemplaza_cada_patron_por_su_marca(String original, String esperado) {
        assertThat(DepuradorDeTexto.depurar(original)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2 cafés y 1 pan",
            "Calle 45 # 12-30",
            "Almuerzo del 05/12",
            "Uber al aeropuerto",
            "Recarga de 20000"
    })
    void conserva_los_numeros_cortos_y_el_resto_del_texto(String original) {
        assertThat(DepuradorDeTexto.depurar(original)).isEqualTo(original);
    }

    @Test
    void quita_los_espacios_sobrantes() {
        assertThat(DepuradorDeTexto.depurar("  Pago   de\tarriendo  ")).isEqualTo("Pago de arriendo");
    }

    @Test
    void un_texto_nulo_sigue_siendo_nulo() {
        assertThat(DepuradorDeTexto.depurar(null)).isNull();
    }

    @Test
    void depurar_dos_veces_da_el_mismo_resultado() {
        String una = DepuradorDeTexto.depurar("Pago a juan@mail.com 3001234567 cc 1023456789");

        assertThat(DepuradorDeTexto.depurar(una)).isEqualTo(una);
        assertThat(DepuradorDeTexto.estaDepurado(una)).isTrue();
        assertThat(DepuradorDeTexto.estaDepurado("Pago a juan@mail.com")).isFalse();
    }
}
