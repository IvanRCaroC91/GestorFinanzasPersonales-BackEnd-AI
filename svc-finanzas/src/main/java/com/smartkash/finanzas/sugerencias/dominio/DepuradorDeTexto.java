package com.smartkash.finanzas.sugerencias.dominio;

import java.util.regex.Pattern;

/**
 * Filtro de salida hacia el proveedor de IA: quita del texto los datos que identifican a una
 * persona antes de que salga del servicio.
 *
 * <p>Reemplaza, en este orden, los correos por {@value #MARCA_CORREO}, los teléfonos colombianos
 * (celulares de 10 dígitos que empiezan por 3 y fijos que empiezan por 60, con prefijo +57
 * opcional y separadores) por {@value #MARCA_TELEFONO}, y cualquier secuencia de 6 o más dígitos
 * (documentos, cuentas, tarjetas), aunque lleve espacios, puntos o guiones, por
 * {@value #MARCA_NUMERO}. Al final deja un solo espacio entre palabras.</p>
 *
 * <p>Es idempotente: depurar un texto ya depurado no lo cambia.</p>
 */
public final class DepuradorDeTexto {

    public static final String MARCA_CORREO = "[correo]";
    public static final String MARCA_TELEFONO = "[teléfono]";
    public static final String MARCA_NUMERO = "[número]";

    /** Cantidad mínima de dígitos seguidos que se consideran un número identificador. */
    public static final int DIGITOS_DE_UN_NUMERO_LARGO = 6;

    private static final Pattern CORREO = Pattern.compile(
            "[\\p{L}\\d._%+\\-]+@[\\p{L}\\d.\\-]+\\.\\p{L}{2,}");

    private static final Pattern TELEFONO = Pattern.compile(
            "(?<!\\d)(?:\\+?57[\\s.\\-]?)?(?:3\\d{2}|60\\d)[\\s.\\-]?\\d{3}[\\s.\\-]?\\d{4}(?!\\d)");

    private static final Pattern NUMERO_LARGO = Pattern.compile(
            "(?<!\\d)\\d(?:[\\s.\\-]?\\d){" + (DIGITOS_DE_UN_NUMERO_LARGO - 1) + ",}(?!\\d)");

    private static final Pattern ESPACIOS = Pattern.compile("\\s+");

    private DepuradorDeTexto() {
    }

    /**
     * Devuelve el texto sin correos, teléfonos ni números largos.
     *
     * @param texto texto libre; puede ser {@code null}
     * @return el texto depurado, o {@code null} si el original era {@code null}
     */
    public static String depurar(String texto) {
        if (texto == null) {
            return null;
        }
        String resultado = CORREO.matcher(texto).replaceAll(MARCA_CORREO);
        resultado = TELEFONO.matcher(resultado).replaceAll(MARCA_TELEFONO);
        resultado = NUMERO_LARGO.matcher(resultado).replaceAll(MARCA_NUMERO);
        return ESPACIOS.matcher(resultado).replaceAll(" ").strip();
    }

    /** Indica si el texto ya está depurado, es decir, si depurarlo no lo cambia. */
    public static boolean estaDepurado(String texto) {
        return texto == null || texto.equals(depurar(texto));
    }
}
