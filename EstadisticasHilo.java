package com.banco.nominas.model;

/*
 * Almacena y actualiza las estadísticas de ejecución correspondientes a un hilo procesador.
 * Parámetros: idHilo - identificador numérico del hilo.
 * Salidas: facilita los totales de transferencias e importes procesados y pagados por el hilo.
 */
public class EstadisticasHilo {

    private final int idHilo;
    private int totalProcesadas;
    private int internasProcesadas;
    private int externasProcesadas;
    private int sinSaldoProcesadas;
    private int pagadas;
    private double importeTotalProcesado;
    private double importeTotalPagado;

    /*
     * Crea un registro de estadísticas inicializado a cero para el hilo indicado.
     * Parámetros: idHilo - identificador del hilo.
     * Devuelve: instancia de EstadisticasHilo.
     */
    public EstadisticasHilo(int idHilo) {
        this.idHilo = idHilo;
    }

    /*
     * Registra el procesamiento de una transferencia y actualiza contadores e importes.
     * Parámetros: transferencia - transferencia procesada, pagada - indica si hubo saldo suficiente.
     * Devuelve: void.
     */
    public void registrarOperacion(Transferencia transferencia, boolean pagada) {
        this.totalProcesadas++;
        // El importe procesado se contabiliza siempre, haya o no saldo para abonar la transferencia
        this.importeTotalProcesado += transferencia.getImporte();

        if (pagada) {
            this.pagadas++;
            this.importeTotalPagado += transferencia.getImporte();
            if (transferencia.esInterna()) {
                this.internasProcesadas++;
            } else if (transferencia.esExterna()) {
                this.externasProcesadas++;
            }
        } else {
            this.sinSaldoProcesadas++;
        }
    }

    /*
     * Devuelve el identificador del hilo.
     * Parámetros: ninguno.
     * Devuelve: identificador numérico de tipo int.
     */
    public int getIdHilo() {
        return idHilo;
    }

    /*
     * Devuelve el número total de transferencias procesadas por el hilo.
     * Parámetros: ninguno.
     * Devuelve: total de transferencias procesadas de tipo int.
     */
    public int getTotalProcesadas() {
        return totalProcesadas;
    }

    /*
     * Devuelve el número de transferencias internas pagadas por el hilo.
     * Parámetros: ninguno.
     * Devuelve: total de transferencias internas pagadas de tipo int.
     */
    public int getInternasProcesadas() {
        return internasProcesadas;
    }

    /*
     * Devuelve el número de transferencias externas pagadas por el hilo.
     * Parámetros: ninguno.
     * Devuelve: total de transferencias externas pagadas de tipo int.
     */
    public int getExternasProcesadas() {
        return externasProcesadas;
    }

    /*
     * Devuelve el número de transferencias que no pudieron pagarse por falta de saldo.
     * Parámetros: ninguno.
     * Devuelve: total de transferencias sin saldo de tipo int.
     */
    public int getSinSaldoProcesadas() {
        return sinSaldoProcesadas;
    }

    /*
     * Devuelve el número de transferencias pagadas por el hilo.
     * Parámetros: ninguno.
     * Devuelve: total de transferencias pagadas de tipo int.
     */
    public int getPagadas() {
        return pagadas;
    }

    /*
     * Devuelve la suma total de los importes de las transferencias procesadas por el hilo.
     * Parámetros: ninguno.
     * Devuelve: importe total procesado de tipo double.
     */
    public double getImporteTotalProcesado() {
        return importeTotalProcesado;
    }

    /*
     * Devuelve la suma total de los importes de las transferencias pagadas por el hilo.
     * Parámetros: ninguno.
     * Devuelve: importe total pagado de tipo double.
     */
    public double getImporteTotalPagado() {
        return importeTotalPagado;
    }
}