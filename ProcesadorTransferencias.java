package com.banco.nominas.proc;

import com.banco.nominas.config.Constantes;
import com.banco.nominas.model.EstadisticasHilo;
import com.banco.nominas.model.Transferencia;
import java.io.BufferedWriter;
import java.io.IOException;
import java.util.Deque;
import java.util.Locale;

/*
 * Tarea concurrente que extrae transferencias de la cola compartida, aplica el retardo
 * correspondiente si es interna, descuenta saldo de la cuenta de la empresa si hay disponibilidad,
 * escribe el resultado en el fichero adecuado y actualiza las estadísticas del hilo.
 * Parámetros: cola de transferencias, saldo compartido de la empresa, escritores de los tres
 * ficheros de salida, objeto de sincronización de escritura y estadísticas del hilo.
 * Salidas: registra cada transferencia en el archivo correspondiente y acumula los datos del hilo.
 */
public class ProcesadorTransferencias implements Runnable {

    private final Deque<Transferencia> colaTransferencias;
    private final SaldoCuenta saldoEmpresa;
    private final BufferedWriter writerInternas;
    private final BufferedWriter writerExternas;
    private final BufferedWriter writerSinSaldo;
    private final Object lockEscritura;
    private final EstadisticasHilo estadisticas;

    /*
     * Construye una tarea de procesamiento asociada a un hilo trabajador.
     * Parámetros: colaTransferencias - cola compartida de transferencias,
     * saldoEmpresa - saldo sincronizado de la empresa,
     * writerInternas - escritor para transferencias internas pagadas,
     * writerExternas - escritor para transferencias externas pagadas,
     * writerSinSaldo - escritor para transferencias sin saldo suficiente,
     * lockEscritura - objeto monitor para sincronizar la escritura en ficheros,
     * estadisticas - estructura donde se acumulan las métricas del hilo.
     * Devuelve: instancia inicializada de ProcesadorTransferencias.
     */
    public ProcesadorTransferencias(
            Deque<Transferencia> colaTransferencias,
            SaldoCuenta saldoEmpresa,
            BufferedWriter writerInternas,
            BufferedWriter writerExternas,
            BufferedWriter writerSinSaldo,
            Object lockEscritura,
            EstadisticasHilo estadisticas) {
        this.colaTransferencias = colaTransferencias;
        this.saldoEmpresa = saldoEmpresa;
        this.writerInternas = writerInternas;
        this.writerExternas = writerExternas;
        this.writerSinSaldo = writerSinSaldo;
        this.lockEscritura = lockEscritura;
        this.estadisticas = estadisticas;
    }

    /*
     * Ejecuta el bucle de trabajo del hilo: obtiene una transferencia sin duplicarla,
     * gestiona su pago y la guarda en el fichero correspondiente hasta que no queden elementos.
     * Parámetros: ninguno.
     * Devuelve: void.
     */
    @Override
    public void run() {
        while (true) {
            Transferencia actual;
            // Se sincroniza el acceso a la cola para garantizar que cada transferencia se procese una sola vez
            synchronized (colaTransferencias) {
                actual = colaTransferencias.pollFirst();
            }

            if (actual == null) {
                break;
            }

            if (actual.esInterna()) {
                try {
                    Thread.sleep(Constantes.RETARDO_VALIDACION_INTERNA_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }

            boolean pagada = saldoEmpresa.intentarDescontar(actual.getImporte());
            estadisticas.registrarOperacion(actual, pagada);

            String linea = String.format(Locale.US, "%s;%.2f", actual.getCuentaDestino(), actual.getImporte());

            try {
                // Se sincroniza la escritura para evitar que las líneas de distintos hilos se entremezclen
                synchronized (lockEscritura) {
                    if (!pagada) {
                        writerSinSaldo.write(linea);
                        writerSinSaldo.newLine();
                    } else if (actual.esInterna()) {
                        writerInternas.write(linea);
                        writerInternas.newLine();
                    } else if (actual.esExterna()) {
                        writerExternas.write(linea);
                        writerExternas.newLine();
                    }
                }
            } catch (IOException ignored) {
            }
        }
    }

    /*
     * Devuelve las estadísticas acumuladas por este hilo durante su ejecución.
     * Parámetros: ninguno.
     * Devuelve: objeto EstadisticasHilo con los contadores e importes registrados.
     */
    public EstadisticasHilo getEstadisticas() {
        return estadisticas;
    }

    /*
     * Representa el saldo de la cuenta de la empresa con operaciones sincronizadas para evitar
     * condiciones de carrera entre múltiples hilos.
     * Parámetros: saldoInicial - importe inicial disponible en la cuenta.
     * Salidas: permite descontar importes de forma segura y consultar el saldo actual.
     */
    public static class SaldoCuenta {
        private double saldoActual;

        /*
         * Inicializa la cuenta con el saldo de partida indicado.
         * Parámetros: saldoInicial - saldo inicial de la empresa.
         * Devuelve: instancia de SaldoCuenta.
         */
        public SaldoCuenta(double saldoInicial) {
            this.saldoActual = saldoInicial;
        }

        /*
         * Comprueba si hay saldo suficiente y resta el importe de manera atómica.
         * Parámetros: importe - cantidad que se intenta descontar.
         * Devuelve: true si el descuento se realizó, false si no había saldo suficiente.
         */
        public synchronized boolean intentarDescontar(double importe) {
            if (saldoActual >= importe) {
                saldoActual -= importe;
                return true;
            }
            return false;
        }

        /*
         * Devuelve el saldo actual disponible en la cuenta.
         * Parámetros: ninguno.
         * Devuelve: saldo actual de tipo double.
         */
        public synchronized double getSaldoActual() {
            return saldoActual;
        }
    }
}