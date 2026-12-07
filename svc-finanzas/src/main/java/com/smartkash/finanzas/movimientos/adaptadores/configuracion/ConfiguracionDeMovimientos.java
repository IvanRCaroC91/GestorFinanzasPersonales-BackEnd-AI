package com.smartkash.finanzas.movimientos.adaptadores.configuracion;

import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.movimientos.aplicacion.AnularMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.BuscarMovimientos;
import com.smartkash.finanzas.movimientos.aplicacion.CambiarCategoriaDeComercio;
import com.smartkash.finanzas.movimientos.aplicacion.ConsultarComercios;
import com.smartkash.finanzas.movimientos.aplicacion.ConsultarComerciosDelMes;
import com.smartkash.finanzas.movimientos.aplicacion.ConsultarMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.EditarMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.EliminarMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.RegistrarMovimiento;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Configuración de Spring del área de movimientos y comercios.
 * Instancia los casos de uso, que no dependen del framework, con las implementaciones de
 * los puertos y con el reloj del sistema.
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracionDeMovimientos {

    @Bean
    RegistrarMovimiento registrarMovimiento(RepositorioMovimientos movimientos, RepositorioComercios comercios,
                                            RepositorioCategorias categorias) {
        return new RegistrarMovimiento(movimientos, comercios, categorias, Clock.systemUTC());
    }

    @Bean
    ConsultarMovimiento consultarMovimiento(RepositorioMovimientos movimientos) {
        return new ConsultarMovimiento(movimientos);
    }

    @Bean
    BuscarMovimientos buscarMovimientos(RepositorioMovimientos movimientos) {
        return new BuscarMovimientos(movimientos);
    }

    @Bean
    EditarMovimiento editarMovimiento(RepositorioMovimientos movimientos, RepositorioComercios comercios,
                                      RepositorioCategorias categorias) {
        return new EditarMovimiento(movimientos, comercios, categorias, Clock.systemUTC());
    }

    @Bean
    AnularMovimiento anularMovimiento(RepositorioMovimientos movimientos) {
        return new AnularMovimiento(movimientos);
    }

    @Bean
    EliminarMovimiento eliminarMovimiento(RepositorioMovimientos movimientos) {
        return new EliminarMovimiento(movimientos);
    }

    @Bean
    ConsultarComercios consultarComercios(RepositorioComercios comercios) {
        return new ConsultarComercios(comercios);
    }

    @Bean
    ConsultarComerciosDelMes consultarComerciosDelMes(RepositorioComercios comercios,
                                                      RepositorioMovimientos movimientos) {
        return new ConsultarComerciosDelMes(comercios, movimientos);
    }

    @Bean
    CambiarCategoriaDeComercio cambiarCategoriaDeComercio(RepositorioComercios comercios,
                                                          RepositorioCategorias categorias) {
        return new CambiarCategoriaDeComercio(comercios, categorias);
    }
}
