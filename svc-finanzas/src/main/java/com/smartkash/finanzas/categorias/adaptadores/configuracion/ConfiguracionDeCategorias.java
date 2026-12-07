package com.smartkash.finanzas.categorias.adaptadores.configuracion;

import com.smartkash.finanzas.categorias.aplicacion.ActualizarCategoria;
import com.smartkash.finanzas.categorias.aplicacion.ConsultarCategorias;
import com.smartkash.finanzas.categorias.aplicacion.CrearCategoria;
import com.smartkash.finanzas.categorias.aplicacion.EliminarCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración de Spring del área de categorías.
 * Instancia los casos de uso, que no dependen del framework, con la implementación del puerto
 * {@link RepositorioCategorias}.
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracionDeCategorias {

    @Bean
    ConsultarCategorias consultarCategorias(RepositorioCategorias categorias) {
        return new ConsultarCategorias(categorias);
    }

    @Bean
    CrearCategoria crearCategoria(RepositorioCategorias categorias) {
        return new CrearCategoria(categorias);
    }

    @Bean
    ActualizarCategoria actualizarCategoria(RepositorioCategorias categorias) {
        return new ActualizarCategoria(categorias);
    }

    @Bean
    EliminarCategoria eliminarCategoria(RepositorioCategorias categorias) {
        return new EliminarCategoria(categorias);
    }
}