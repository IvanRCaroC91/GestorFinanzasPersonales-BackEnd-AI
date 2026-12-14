package com.smartkash.finanzas.sugerencias.adaptadores.asistente;

import com.smartkash.finanzas.sugerencias.aplicacion.SugerirCategorias;
import com.smartkash.finanzas.sugerencias.puertos.CatalogoDeCategorias;
import com.smartkash.finanzas.sugerencias.puertos.ClasificadorDeIa;
import com.smartkash.finanzas.sugerencias.puertos.ReglasDeComercio;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Configuración de Spring de las sugerencias de categoría y su cliente HTTP hacia el servicio de
 * asistente.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropiedadesDelAsistente.class)
class ConfiguracionDeSugerencias {

    @Bean
    ClasificadorDeIa clasificadorDeIa(PropiedadesDelAsistente propiedades) {
        return new ClasificadorAsistenteHttp(propiedades);
    }

    @Bean
    SugerirCategorias sugerirCategorias(CatalogoDeCategorias catalogo, ReglasDeComercio reglas,
                                        ClasificadorDeIa clasificador, PropiedadesDelAsistente propiedades) {
        return new SugerirCategorias(catalogo, reglas, clasificador,
                ConfiguracionDeSugerencias::tokenDeLaPeticion, propiedades.tiempoLectura());
    }

    private static String tokenDeLaPeticion() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken autenticacion) {
            return autenticacion.getToken().getTokenValue();
        }
        throw new IllegalStateException("No hay un usuario autenticado en la petición");
    }
}
