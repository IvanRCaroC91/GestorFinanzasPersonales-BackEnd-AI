package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.categorias.aplicacion.ConsultarCategorias;
import com.smartkash.finanzas.categorias.aplicacion.CrearCategoria;
import com.smartkash.finanzas.categorias.aplicacion.RenombrarCategoria;
import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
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
 * Expone las categorías del usuario autenticado en {@code /api/v1/categorias}.
 * El propietario se obtiene siempre del token, nunca del cuerpo ni de la ruta.
 */
@RestController
@RequestMapping(CategoriasController.RUTA)
class CategoriasController {

    static final String RUTA = "/api/v1/categorias";

    private final ConsultarCategorias consultarCategorias;
    private final CrearCategoria crearCategoria;
    private final RenombrarCategoria renombrarCategoria;

    CategoriasController(ConsultarCategorias consultarCategorias, CrearCategoria crearCategoria,
                         RenombrarCategoria renombrarCategoria) {
        this.consultarCategorias = consultarCategorias;
        this.crearCategoria = crearCategoria;
        this.renombrarCategoria = renombrarCategoria;
    }

    /** Lista las categorías del usuario, filtradas por tipo si se indica. */
    @GetMapping
    List<CategoriaRespuesta> listar(@AuthenticationPrincipal Jwt token,
                                    @RequestParam(required = false) TipoDeCategoria tipo) {
        return consultarCategorias.consultar(duenoDe(token), tipo).stream()
                .map(CategoriaRespuesta::de)
                .toList();
    }

    /** Crea una categoría y responde 201 con su ubicación. */
    @PostMapping
    ResponseEntity<CategoriaRespuesta> crear(@AuthenticationPrincipal Jwt token,
                                             @Valid @RequestBody CrearCategoriaSolicitud solicitud) {
        Categoria creada = crearCategoria.crear(duenoDe(token), solicitud.tipo(), solicitud.nombre());
        return ResponseEntity.created(URI.create(RUTA + "/" + creada.id()))
                .body(CategoriaRespuesta.de(creada));
    }

    /** Renombra una categoría comprobando la versión recibida. */
    @PatchMapping("/{id}")
    CategoriaRespuesta renombrar(@AuthenticationPrincipal Jwt token,
                                 @PathVariable UUID id,
                                 @Valid @RequestBody RenombrarCategoriaSolicitud solicitud) {
        return CategoriaRespuesta.de(
                renombrarCategoria.renombrar(duenoDe(token), id, solicitud.nombre(), solicitud.version()));
    }

    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}