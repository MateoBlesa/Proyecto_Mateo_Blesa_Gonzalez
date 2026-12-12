package com.banco.nominas.model;

/*
 * Representa una transferencia de nómina con su cuenta de destino e importe asociado.
 * Parámetros: cuentaDestino - cuenta bancaria de nueve dígitos, importe - cantidad a transferir.
 * Salidas: expone los datos de la transferencia y permite determinar si es interna o externa.
 */
public class Transferencia {

    private final String cuentaDestino;
    private final double importe;

    /*
     * Crea una transferencia con los datos indicados.
     * Parámetros: cuentaDestino - número de cuenta de destino, importe - cantidad de la transferencia.
     * Devuelve: instancia de Transferencia.
     */
    public Transferencia(String cuentaDestino, double importe) {
        this.cuentaDestino = cuentaDestino;
        this.importe = importe;
    }

    /*
     * Devuelve la cuenta bancaria de destino.
     * Parámetros: ninguno.
     * Devuelve: cadena con el número de cuenta.
     */
    public String getCuentaDestino() {
        return cuentaDestino;
    }

    /*
     * Devuelve el importe de la transferencia.
     * Parámetros: ninguno.
     * Devuelve: importe de tipo double.
     */
    public double getImporte() {
        return importe;
    }

    /*
     * Indica si la transferencia es interna según su primer dígito ('1').
     * Parámetros: ninguno.
     * Devuelve: true si comienza por '1', false en caso contrario.
     */
    public boolean esInterna() {
        return cuentaDestino != null && cuentaDestino.startsWith("1");
    }

    /*
     * Indica si la transferencia es externa según su primer dígito ('2').
     * Parámetros: ninguno.
     * Devuelve: true si comienza por '2', false en caso contrario.
     */
    public boolean esExterna() {
        return cuentaDestino != null && cuentaDestino.startsWith("2");
    }
}