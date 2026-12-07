package com.smartkash.finanzas.categorias.adaptadores.web;

import com.smartkash.finanzas.categorias.aplicacion.ActualizarCategoria;
import com.smartkash.finanzas.categorias.aplicacion.ConsultarCategorias;
import com.smartkash.finanzas.categorias.aplicacion.CrearCategoria;
import com.smartkash.finanzas.categorias.aplicacion.EliminarCategoria;
import com.smartkash.finanzas.categorias.dominio.Categoria;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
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
    private final ActualizarCategoria actualizarCategoria;
    private final EliminarCategoria eliminarCategoria;

    CategoriasController(ConsultarCategorias consultarCategorias, CrearCategoria crearCategoria,
                         ActualizarCategoria actualizarCategoria, EliminarCategoria eliminarCategoria) {
        this.consultarCategorias = consultarCategorias;
        this.crearCategoria = crearCategoria;
        this.actualizarCategoria = actualizarCategoria;
        this.eliminarCategoria = eliminarCategoria;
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
        Categoria creada = crearCategoria.crear(
                duenoDe(token), solicitud.tipo(), solicitud.nombre(), solicitud.color(), solicitud.icono());
        return ResponseEntity.created(URI.create(RUTA + "/" + creada.id()))
                .body(CategoriaRespuesta.de(creada));
    }

    /** Cambia el nombre, el color o el ícono comprobando la versión recibida. */
    @PatchMapping("/{id}")
    CategoriaRespuesta actualizar(@AuthenticationPrincipal Jwt token,
                                  @PathVariable UUID id,
                                  @Valid @RequestBody ActualizarCategoriaSolicitud solicitud) {
        return CategoriaRespuesta.de(actualizarCategoria.actualizar(duenoDe(token), id, solicitud.aCambios()));
    }

    /** Elimina una categoría sin uso y responde 204; si está en uso responde 409. */
    @DeleteMapping("/{id}")
    ResponseEntity<Void> eliminar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        eliminarCategoria.eliminar(duenoDe(token), id);
        return ResponseEntity.noContent().build();
    }

    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}