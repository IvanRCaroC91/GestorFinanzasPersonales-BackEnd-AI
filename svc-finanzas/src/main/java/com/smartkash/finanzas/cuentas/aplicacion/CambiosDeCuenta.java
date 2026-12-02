package com.smartkash.finanzas.cuentas.aplicacion;

/**
 * Cambios que la persona pide sobre una de sus cuentas, tal como los entiende el caso de uso.
 *
 * <p>Qué es un comando: un objeto que describe una intención ("cambia esto"), sin decir cómo
 * se hace. El caso de uso lo recibe y decide.</p>
 *
 * <p>Campos opcionales: {@code nombre} y {@code archivada} valen {@code null} cuando no se
 * piden. Por eso {@code archivada} es {@code Boolean} y no {@code boolean}: el objeto admite
 * "no enviado", el primitivo no. Se usa {@code null} y no {@code Optional} porque
 * {@code Optional} está pensado para valores de retorno, no para campos.</p>
 *
 * <p>Qué no incluye: ni el dueño (llega aparte, tomado del token), ni el identificador de la
 * cuenta (llega aparte, de la dirección), ni lo que no se puede cambiar en una cuenta (tipo,
 * saldo inicial, fecha de inicio). No valida nada: las reglas del nombre viven en la cuenta.</p>
 *
 * @param nombre    nombre nuevo, o {@code null} si no se cambia
 * @param archivada {@code true} para archivar, {@code false} para reactivar, {@code null} si no
 *                  se cambia
 * @param version   versión de la cuenta que la persona leyó antes de editarla
 */
public record CambiosDeCuenta(String nombre, Boolean archivada, long version) {
}
