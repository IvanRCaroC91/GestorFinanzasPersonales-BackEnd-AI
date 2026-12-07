package com.smartkash.finanzas.presupuestos.adaptadores.configuracion;

import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.presupuestos.aplicacion.CambiarLimite;
import com.smartkash.finanzas.presupuestos.aplicacion.ConsultarPresupuestos;
import com.smartkash.finanzas.presupuestos.aplicacion.CopiarPresupuestos;
import com.smartkash.finanzas.presupuestos.aplicacion.CrearPresupuesto;
import com.smartkash.finanzas.presupuestos.aplicacion.EliminarPresupuesto;
import com.smartkash.finanzas.presupuestos.puertos.RepositorioPresupuestos;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración de Spring del área de presupuestos.
 * Instancia los casos de uso, que no dependen del framework, con las implementaciones de
 * los puertos.
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracionDePresupuestos {

    @Bean
    ConsultarPresupuestos consultarPresupuestos(RepositorioPresupuestos presupuestos) {
        return new ConsultarPresupuestos(presupuestos);
    }

    @Bean
    CrearPresupuesto crearPresupuesto(RepositorioPresupuestos presupuestos, RepositorioCategorias categorias) {
        return new CrearPresupuesto(presupuestos, categorias);
    }

    @Bean
    CambiarLimite cambiarLimite(RepositorioPresupuestos presupuestos) {
        return new CambiarLimite(presupuestos);
    }

    @Bean
    EliminarPresupuesto eliminarPresupuesto(RepositorioPresupuestos presupuestos) {
        return new EliminarPresupuesto(presupuestos);
    }

    @Bean
    CopiarPresupuestos copiarPresupuestos(RepositorioPresupuestos presupuestos) {
        return new CopiarPresupuestos(presupuestos);
    }
}
