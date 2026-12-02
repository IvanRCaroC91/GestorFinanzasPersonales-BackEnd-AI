package com.smartkash.finanzas.cuentas.aplicacion;

import com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import com.smartkash.finanzas.cuentas.puertos.RepositorioCuentas;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: crear una cuenta nueva para una persona.
 *
 * <p>Qué hace: construye la cuenta (lo que aplica las reglas del dominio), comprueba que no
 * choque con las que la persona ya tiene y la guarda.</p>
 *
 * <p>Regla de seguridad: el dueño llega como parámetro y quien llama lo toma del token de
 * acceso, nunca de lo que escribió el cliente. La cuenta siempre se guarda a su nombre.</p>
 *
 * <p>Una cuenta nueva empieza en la versión 0: todavía no se ha cambiado nunca.</p>
 *
 * <p>Por qué comprueba antes de guardar si la base de datos ya lo impide: la comprobación
 * previa da una respuesta clara en el caso normal. Si dos peticiones simultáneas pasan la
 * comprobación a la vez, quien lo impide es la base de datos, y el adaptador convierte ese
 * fallo en la misma excepción.</p>
 *
 * <p>Es Java puro: no usa Spring. Las clases de configuración lo crean desde fuera.</p>
 */
public class CrearCuenta {

    private final RepositorioCuentas cuentas;

    /**
     * Crea el caso de uso con el repositorio por el que se leen y guardan las cuentas.
     *
     * @param cuentas el puerto por el que se accede a las cuentas
     * @throws NullPointerException si falta el repositorio
     */
    public CrearCuenta(RepositorioCuentas cuentas) {
        this.cuentas = Objects.requireNonNull(cuentas, "El repositorio de cuentas es obligatorio");
    }

    /**
     * Crea una cuenta a nombre de la persona.
     *
     * <p>El orden importa: primero se construye la cuenta, para que las reglas del dominio
     * rechacen los datos inválidos sin consultar nada y para que el nombre quede ya sin espacios
     * sobrantes; ese nombre limpio es el que se comprueba y el que se guarda. La predeterminada
     * solo se consulta si la cuenta nueva pide serlo.</p>
     *
     * @param usuarioId identificador del dueño, tomado del token de acceso
     * @param datos     los datos de la cuenta nueva
     * @return la cuenta creada, ya con su identificador
     * @throws NullPointerException     si falta el usuario o los datos, o algún dato obligatorio
     * @throws IllegalArgumentException si el nombre o el saldo incumplen las reglas de la cuenta
     * @throws ConflictoDeCuenta        si ya tiene una cuenta con ese nombre, o ya tiene una
     *                                  predeterminada y esta también lo pide
     */
    public Cuenta crear(UUID usuarioId, NuevaCuenta datos) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(datos, "Los datos de la cuenta son obligatorios");

        Cuenta cuenta = new Cuenta(
                UUID.randomUUID(),
                datos.tipo(),
                datos.nombre(),
                datos.saldoInicial(),
                datos.fechaInicio(),
                datos.predeterminada(),
                false,
                0L);

        if (cuentas.existeNombre(usuarioId, cuenta.nombre())) {
            throw ConflictoDeCuenta.nombreRepetido();
        }
        if (cuenta.predeterminada() && cuentas.existePredeterminada(usuarioId)) {
            throw ConflictoDeCuenta.predeterminadaExistente();
        }

        return cuentas.guardar(usuarioId, cuenta);
    }
}
