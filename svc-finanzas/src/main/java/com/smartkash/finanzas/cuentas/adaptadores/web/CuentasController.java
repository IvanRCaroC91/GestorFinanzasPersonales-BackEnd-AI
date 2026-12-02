package com.smartkash.finanzas.cuentas.adaptadores.web;

import com.smartkash.finanzas.cuentas.aplicacion.ConsultarCuentas;
import com.smartkash.finanzas.cuentas.aplicacion.CrearCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * Rutas para consultar y crear las cuentas de la persona autenticada.
 *
 * <p>Qué hace: recibe la petición, toma de ella el identificador de la persona y se lo entrega
 * al caso de uso. No consulta la base de datos ni aplica reglas de negocio: solo traduce entre
 * HTTP y los casos de uso.</p>
 *
 * <p>Regla de seguridad: el dueño de las cuentas se toma del dato {@code sub} del token de
 * acceso, que Spring Security ya verificó (firma, caducidad, emisor y destinatario). Nunca se
 * lee de la dirección ni del cuerpo de la petición, así que nadie puede pedir ni crear cuentas
 * a nombre de otra persona.</p>
 *
 * <p>Qué es {@code @AuthenticationPrincipal}: le pide a Spring Security el token que ya
 * validó para esta petición, de donde se lee el identificador.</p>
 */
@RestController
@RequestMapping(CuentasController.RUTA)
class CuentasController {

    /** Dirección base de las rutas de cuentas. */
    static final String RUTA = "/api/v1/cuentas";

    private final ConsultarCuentas consultarCuentas;
    private final CrearCuenta crearCuenta;

    /**
     * @param consultarCuentas el caso de uso que lista las cuentas; lo entrega Spring
     * @param crearCuenta      el caso de uso que crea una cuenta; lo entrega Spring
     */
    CuentasController(ConsultarCuentas consultarCuentas, CrearCuenta crearCuenta) {
        this.consultarCuentas = consultarCuentas;
        this.crearCuenta = crearCuenta;
    }

    /**
     * Lista las cuentas de la persona autenticada, incluidas las archivadas, ordenadas por
     * nombre.
     *
     * @param token el token de acceso ya verificado; su dato {@code sub} es el dueño
     * @return sus cuentas; una lista vacía si no tiene ninguna
     */
    @GetMapping
    List<CuentaRespuesta> listar(@AuthenticationPrincipal Jwt token) {
        // Por ahora se conserva el comportamiento de siempre (todas, también las archivadas).
        return consultarCuentas.consultarCuentasUsuario(duenoDe(token), true).stream()
                .map(CuentaRespuesta::de)
                .toList();
    }

    /**
     * Crea una cuenta a nombre de la persona autenticada.
     *
     * <p>Antes de entrar aquí, Spring ya comprobó que el cuerpo es un JSON legible, sin campos
     * desconocidos, y que cumple las reglas de {@link CrearCuentaSolicitud} ({@code @Valid}); si
     * no, responde 400 sin llegar a este método. Lo que una anotación no puede saber, como si el
     * nombre ya existe, lo decide el caso de uso, y su conflicto lo convierte en 409
     * {@link ManejadorErroresDeCuentas}.</p>
     *
     * <p>La cabecera {@code Location} es relativa: la ruta de la cuenta dentro de este servicio.
     * Así no depende del nombre de máquina ni del puerto, que delante de un gateway serían otros.</p>
     *
     * @param token     el token de acceso ya verificado; su dato {@code sub} es el dueño
     * @param solicitud los datos de la cuenta nueva
     * @return código 201, la ubicación de la cuenta en la cabecera {@code Location} y la cuenta
     *         creada en el cuerpo
     */
    @PostMapping
    ResponseEntity<CuentaRespuesta> crear(@AuthenticationPrincipal Jwt token,
                                          @Valid @RequestBody CrearCuentaSolicitud solicitud) {
        Cuenta creada = crearCuenta.crear(duenoDe(token), solicitud.aNuevaCuenta());
        return ResponseEntity.created(URI.create(RUTA + "/" + creada.id()))
                .body(CuentaRespuesta.de(creada));
    }

    /** Toma del token el identificador del dueño: su dato {@code sub}. */
    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
