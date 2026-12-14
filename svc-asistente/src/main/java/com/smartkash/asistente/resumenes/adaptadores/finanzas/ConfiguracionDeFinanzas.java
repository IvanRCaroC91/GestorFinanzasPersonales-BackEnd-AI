package com.smartkash.asistente.resumenes.adaptadores.finanzas;

import com.smartkash.asistente.resumenes.puertos.LecturaDeFinanzas;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Crea la lectura de finanzas, que usa el token de la petición que se está atendiendo. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropiedadesDeFinanzas.class)
class ConfiguracionDeFinanzas {

    @Bean
    LecturaDeFinanzas lecturaDeFinanzas(PropiedadesDeFinanzas propiedades) {
        return new LecturaDeFinanzasHttp(propiedades, ConfiguracionDeFinanzas::tokenDeLaPeticion);
    }

    private static String tokenDeLaPeticion() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken autenticacion) {
            return autenticacion.getToken().getTokenValue();
        }
        throw new IllegalStateException("No hay un usuario autenticado en la petición");
    }
}
