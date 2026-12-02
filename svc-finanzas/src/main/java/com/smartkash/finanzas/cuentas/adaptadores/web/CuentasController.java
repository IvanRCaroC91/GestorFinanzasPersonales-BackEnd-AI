package com.smartkash.finanzas.cuentas.adaptadores.web;

import com.smartkash.finanzas.cuentas.aplicacion.ActualizarCuenta;
import com.smartkash.finanzas.cuentas.aplicacion.ConsultarCuentas;
import com.smartkash.finanzas.cuentas.aplicacion.CrearCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * Rutas para consultar, crear y editar las cuentas de la persona autenticada.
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
    private final ActualizarCuenta actualizarCuenta;

    /**
     * @param consultarCuentas el caso de uso que lista las cuentas; lo entrega Spring
     * @param crearCuenta      el caso de uso que crea una cuenta; lo entrega Spring
     * @param actualizarCuenta el caso de uso que cambia una cuenta; lo entrega Spring
     */
    CuentasController(ConsultarCuentas consultarCuentas, CrearCuenta crearCuenta,
                      ActualizarCuenta actualizarCuenta) {
        this.consultarCuentas = consultarCuentas;
        this.crearCuenta = crearCuenta;
        this.actualizarCuenta = actualizarCuenta;
    }

    /**
     * Lista las cuentas de la persona autenticada, ordenadas por nombre.
     *
     * <p>Por defecto deja fuera las archivadas, que es lo que necesita casi siempre la pantalla
     * (elegir una cuenta para un registro nuevo). Con {@code ?incluirArchivadas=true} las
     * incluye. Un valor que no sea {@code true} o {@code false} responde 400: Spring no puede
     * convertirlo y no llega a este método.</p>
     *
     * @param token             el token de acceso ya verificado; su dato {@code sub} es el dueño
     * @param incluirArchivadas si se incluyen también las archivadas; {@code false} si no se envía
     * @return sus cuentas; una lista vacía si no tiene ninguna que cumpla el filtro
     */
    @GetMapping
    List<CuentaRespuesta> listar(@AuthenticationPrincipal Jwt token,
                                 @RequestParam(defaultValue = "false") boolean incluirArchivadas) {
        return consultarCuentas.consultarCuentasUsuario(duenoDe(token), incluirArchivadas).stream()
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

    /**
     * Cambia el nombre de una cuenta de la persona autenticada, la archiva o la reactiva.
     *
     * <p>Antes de entrar aquí, Spring ya comprobó tres cosas, y si alguna falla responde 400 sin
     * llegar a este método: que el identificador de la dirección es un UUID, que el cuerpo es un
     * JSON legible y sin campos desconocidos, y que cumple las reglas de
     * {@link ActualizarCuentaSolicitud} ({@code @Valid}). El resto lo decide el caso de uso, y
     * {@link ManejadorErroresDeCuentas} convierte sus avisos: si la cuenta no está entre las de
     * la persona, en 404; si la versión está desactualizada o el nombre ya se usa, en 409.</p>
     *
     * <p>Regla de seguridad: la cuenta se busca siempre con el dueño del token. El identificador
     * de la dirección solo dice qué cuenta, nunca de quién; por eso una cuenta ajena responde lo
     * mismo que una inexistente.</p>
     *
     * @param token     el token de acceso ya verificado; su dato {@code sub} es el dueño
     * @param id        identificador de la cuenta, tomado de la dirección
     * @param solicitud los cambios pedidos y la versión leída
     * @return código 200 y la cuenta tal como quedó, con su versión nueva
     */
    @PatchMapping("/{id}")
    CuentaRespuesta actualizar(@AuthenticationPrincipal Jwt token,
                               @PathVariable UUID id,
                               @Valid @RequestBody ActualizarCuentaSolicitud solicitud) {
        return CuentaRespuesta.de(actualizarCuenta.actualizar(duenoDe(token), id, solicitud.aCambios()));
    }

    /** Toma del token el identificador del dueño: su dato {@code sub}. */
    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
