package com.smartkash.asistente.clasificacion.adaptadores.ia;

import com.smartkash.asistente.clasificacion.dominio.CategoriaCandidata;
import com.smartkash.asistente.clasificacion.dominio.RespuestaDelProveedor;
import com.smartkash.asistente.clasificacion.dominio.SolicitudAlProveedor;
import com.smartkash.asistente.clasificacion.puertos.ProveedorDeClasificacion;
import com.smartkash.asistente.ia.DepuradorDeTexto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Proveedor de IA simulado y determinista para clasificar movimientos sin salir del servicio.
 * Compara palabras de la descripción y el comercio contra los nombres de las candidatas y un
 * diccionario de términos relacionados.
 */
public final class ProveedorSimulado implements ProveedorDeClasificacion {

    private static final BigDecimal CONFIANZA_BASE = new BigDecimal("0.40");
    private static final BigDecimal CONFIANZA_POR_PUNTO = new BigDecimal("0.15");
    private static final BigDecimal CONFIANZA_MAXIMA = new BigDecimal("0.95");
    private static final int PUNTOS_COINCIDENCIA_DIRECTA = 2;
    private static final int PUNTOS_PALABRA_RELACIONADA = 1;
    private static final int LARGO_MINIMO_DE_PALABRA = 3;
    private static final int LARGO_MINIMO_PARA_COMPARAR_COMIENZOS = 4;

    private static final Pattern MARCAS = Pattern.compile(Pattern.quote(DepuradorDeTexto.MARCA_CORREO)
            + "|" + Pattern.quote(DepuradorDeTexto.MARCA_TELEFONO)
            + "|" + Pattern.quote(DepuradorDeTexto.MARCA_NUMERO));
    private static final Pattern TILDES = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARADORES = Pattern.compile("[^a-z0-9]+");

    private static final Map<String, Set<String>> RELACIONADAS = Map.ofEntries(
            Map.entry("transporte", Set.of("uber", "didi", "taxi", "bus", "transmilenio", "metro", "gasolina",
                    "peaje", "parqueadero")),
            Map.entry("mercado", Set.of("supermercado", "exito", "carulla", "olimpica", "jumbo", "d1", "ara",
                    "fruver", "tienda")),
            Map.entry("salud", Set.of("drogueria", "farmacia", "medicamentos", "clinica", "medico", "eps",
                    "odontologo", "laboratorio")),
            Map.entry("cafeteria", Set.of("cafe", "tinto", "panaderia", "starbucks", "postre")),
            Map.entry("servicios", Set.of("energia", "agua", "gas", "internet", "acueducto", "recarga", "enel",
                    "epm", "claro", "movistar", "tigo")),
            Map.entry("ropa", Set.of("zapatos", "camisa", "pantalon", "vestido", "calzado")),
            Map.entry("aseo", Set.of("detergente", "jabon", "limpieza", "shampoo", "papel")),
            Map.entry("mascotas", Set.of("veterinaria", "perro", "gato", "concentrado")),
            Map.entry("educacion", Set.of("universidad", "colegio", "curso", "matricula", "libros")),
            Map.entry("tecnologia", Set.of("computador", "portatil", "audifonos", "tablet", "software")),
            Map.entry("seguros", Set.of("poliza", "soat", "seguro")),
            Map.entry("salario", Set.of("nomina", "sueldo", "quincena", "prima")),
            Map.entry("inversiones", Set.of("dividendos", "cdt", "intereses", "rendimientos")));

    /**
     * Elige entre las candidatas de la solicitud por coincidencia de palabras.
     *
     * @param solicitud carga mínima ya depurada
     * @return la candidata con más puntos y su confianza, o vacío si ninguna coincide
     */
    @Override
    public Optional<RespuestaDelProveedor> clasificar(SolicitudAlProveedor solicitud) {
        Set<String> palabrasDelTexto = palabras(solicitud.descripcion() + " "
                + (solicitud.comercio() == null ? "" : solicitud.comercio()));
        return solicitud.candidatas().stream()
                .map(candidata -> new Puntuacion(candidata, puntos(candidata, palabrasDelTexto)))
                .filter(puntuacion -> puntuacion.puntos() > 0)
                .min(Comparator.comparingInt(Puntuacion::puntos).reversed()
                        .thenComparing(p -> p.candidata().nombre())
                        .thenComparing(p -> p.candidata().id()))
                .map(p -> new RespuestaDelProveedor(p.candidata().id(), confianza(p.puntos())));
    }

    private static int puntos(CategoriaCandidata candidata, Set<String> palabrasDelTexto) {
        int total = 0;
        for (String palabra : palabras(candidata.nombre())) {
            if (palabrasDelTexto.stream().anyMatch(otra -> coinciden(palabra, otra))) {
                total += PUNTOS_COINCIDENCIA_DIRECTA;
            } else if (palabrasDelTexto.stream().anyMatch(RELACIONADAS.getOrDefault(palabra, Set.of())::contains)) {
                total += PUNTOS_PALABRA_RELACIONADA;
            }
        }
        return total;
    }

    private static boolean coinciden(String una, String otra) {
        if (una.equals(otra)) {
            return true;
        }
        boolean largas = una.length() >= LARGO_MINIMO_PARA_COMPARAR_COMIENZOS
                && otra.length() >= LARGO_MINIMO_PARA_COMPARAR_COMIENZOS;
        return largas && (una.startsWith(otra) || otra.startsWith(una));
    }

    private static Set<String> palabras(String texto) {
        String sinMarcas = MARCAS.matcher(texto).replaceAll(" ");
        String sinTildes = TILDES.matcher(Normalizer.normalize(sinMarcas, Normalizer.Form.NFD)).replaceAll("");
        return Arrays.stream(SEPARADORES.split(sinTildes.toLowerCase(Locale.ROOT)))
                .filter(palabra -> palabra.length() >= LARGO_MINIMO_DE_PALABRA || esRelacionada(palabra))
                .collect(Collectors.toSet());
    }

    private static boolean esRelacionada(String palabra) {
        return !palabra.isEmpty() && RELACIONADAS.values().stream().anyMatch(s -> s.contains(palabra));
    }

    private static BigDecimal confianza(int puntos) {
        BigDecimal calculada = CONFIANZA_BASE.add(CONFIANZA_POR_PUNTO.multiply(BigDecimal.valueOf(puntos)));
        return calculada.min(CONFIANZA_MAXIMA).setScale(2, RoundingMode.HALF_UP);
    }

    private record Puntuacion(CategoriaCandidata candidata, int puntos) {
    }
}
