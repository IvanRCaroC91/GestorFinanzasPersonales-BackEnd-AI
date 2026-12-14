package com.smartkash.asistente.seguridad;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.time.Duration;

/**
 * Define cómo se valida el token de acceso y qué se responde cuando falta o no vale.
 *
 * <p>Toda ruta exige token, salvo las dos de salud. El servicio no guarda sesión ni usa cookies:
 * el token viaja en la cabecera {@code Authorization}, por lo que no necesita protección CSRF
 * (peticiones falsificadas desde otra web).</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableConfigurationProperties(PropiedadesDeSeguridad.class)
class ConfiguracionDeSeguridad {

    /** Destinatario que debe figurar en todo token: el mismo que pone el servicio de identidad. */
    private static final String DESTINATARIO = "api";

    /** Diferencia de reloj que se tolera al comprobar la caducidad de un token. */
    private static final Duration MARGEN_DE_RELOJES = Duration.ofSeconds(60);

    /**
     * Crea el validador de tokens: firma RS256, caducidad obligatoria, emisor y destinatario.
     *
     * <p>Las claves públicas se descargan del servicio de identidad al llegar el primer token, así
     * que este servicio arranca aunque identidad no esté disponible.</p>
     *
     * @param propiedades la dirección de las claves y el emisor exigido
     * @return el validador
     */
    @Bean
    JwtDecoder validadorDeTokens(PropiedadesDeSeguridad propiedades) {
        JwtTimestampValidator caducidad = new JwtTimestampValidator(MARGEN_DE_RELOJES);
        caducidad.setAllowEmptyExpiryClaim(false);

        NimbusJwtDecoder validador = NimbusJwtDecoder.withJwkSetUri(propiedades.jwksUri())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        validador.setJwtValidator(JwtValidators.createDefaultWithValidators(
                caducidad,
                new JwtIssuerValidator(propiedades.emisor()),
                new JwtAudienceValidator(DESTINATARIO)));
        return validador;
    }

    /**
     * Arma la cadena de filtros que atraviesa cada petición.
     *
     * @param http      el constructor de la cadena que entrega Spring Security
     * @param validador el validador de tokens
     * @param resolutor el mecanismo de Spring MVC que busca el manejador de cada error; se pide
     *                  por su nombre porque hay más de uno de ese tipo
     * @return la cadena de filtros
     * @throws Exception si la configuración no es válida
     */
    @Bean
    SecurityFilterChain cadenaDeFiltros(
            HttpSecurity http,
            JwtDecoder validador,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolutor) throws Exception {

        // Los errores de los filtros se reenvían a Spring MVC para que los atienda
        // ManejadorErroresDeAutenticacion, con el mismo formato que el resto de errores.
        AuthenticationEntryPoint puntoDeEntrada =
                (peticion, respuesta, error) -> resolutor.resolveException(peticion, respuesta, null, error);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Evita guardar en una sesión la petición rechazada.
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                // Única excepción: Docker consulta la salud sin credenciales.
                .authorizeHttpRequests(rutas -> rutas
                        .requestMatchers(HttpMethod.GET,
                                "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(servidor -> servidor
                        .authenticationEntryPoint(puntoDeEntrada)
                        .jwt(jwt -> jwt
                                .decoder(validador)
                                .jwtAuthenticationConverter(conversorDeRoles())))
                .exceptionHandling(errores -> errores.authenticationEntryPoint(puntoDeEntrada));

        return http.build();
    }

    /* Convierte el dato "roles" del token en permisos con el prefijo ROLE_ (USUARIO → ROLE_USUARIO). */
    private static JwtAuthenticationConverter conversorDeRoles() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(roles);
        return conversor;
    }
}
