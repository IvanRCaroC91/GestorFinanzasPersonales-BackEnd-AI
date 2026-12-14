package com.smartkash.asistente;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Fabrica tokens firmados con la misma forma que los del servicio de identidad.
 *
 * <p>Las claves se generan en memoria en cada ejecución; ninguna se guarda en el repositorio.</p>
 */
public final class TokensDePrueba {

    /** Emisor inventado; es el mismo que {@link EntornoDePruebas} entrega al servicio. */
    public static final String EMISOR = "https://identidad.pruebas.invalid";

    private static final Duration VIGENCIA = Duration.ofMinutes(15);

    private TokensDePrueba() {
    }

    /**
     * Genera una clave RSA de 2048 bits con un identificador al azar.
     *
     * @return la clave, con su parte pública y su parte privada
     */
    public static RSAKey claveNueva() {
        try {
            return new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Prepara los datos de un token correcto. Cada prueba cambia solo el dato que quiere estropear.
     *
     * @return los datos, listos para modificarse y firmarse
     */
    public static JWTClaimsSet.Builder datosValidos() {
        Instant ahora = Instant.now();
        return new JWTClaimsSet.Builder()
                .issuer(EMISOR)
                .audience("api")
                .subject(UUID.randomUUID().toString())
                .claim("roles", List.of("USUARIO"))
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(ahora))
                .expirationTime(Date.from(ahora.plus(VIGENCIA)));
    }

    /**
     * Firma unos datos.
     *
     * @param clave     clave privada; su identificador va en la cabecera
     * @param algoritmo algoritmo de firma RSA
     * @param datos     lo que lleva el token
     * @return el token en texto, listo para la cabecera {@code Authorization}
     */
    public static String firmar(RSAKey clave, JWSAlgorithm algoritmo, JWTClaimsSet datos) {
        try {
            SignedJWT token = new SignedJWT(
                    new JWSHeader.Builder(algoritmo).keyID(clave.getKeyID()).build(), datos);
            token.sign(new RSASSASigner(clave));
            return token.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
