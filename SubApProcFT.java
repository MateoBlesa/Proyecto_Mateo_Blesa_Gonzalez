package com.banco.nominas.proc;

import com.banco.nominas.config.Constantes;
import com.banco.nominas.model.EstadisticasHilo;
import com.banco.nominas.model.Transferencia;
import com.banco.nominas.proc.ProcesadorTransferencias.SaldoCuenta;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/*
 * Subaplicación que aguarda la disponibilidad del fichero de transferencias (sin archivo de bloqueo),
 * lo carga en memoria, procesa sus registros en paralelo mediante un conjunto de hilos y genera los
 * ficheros de salida junto con el informe de resultados.
 * Parámetros: recibe por argumentos ruta, nombre del fichero, número de transferencias esperadas
 * y número de hilos; además lee los nombres de archivos y el delimitador desde propiedades si existen.
 * Salidas: genera los ficheros de transferencias internas, externas y sin saldo, muestra el resumen
 * por consola y finaliza con un código de estado.
 */
public class SubApProcFT {

    /*
     * Coordina la espera del fichero, su validación y lectura, el procesamiento concurrente
     * con ExecutorService y la presentación del informe final.
     * Parámetros: args - argumentos de entrada (ruta, nombre del fichero, nº transferencias, nº hilos).
     * Devuelve: void (finaliza mediante System.exit).
     */
    public static void main(String[] args) {
        if (args.length < 4) {
            System.exit(Constantes.COD_ERROR_ARGUMENTOS);
        }

        String ruta = args[0].trim().isEmpty() ? Constantes.RUTA_FICHERO_DEFECTO : args[0].trim();
        String nombreFichero = args[1].trim().isEmpty() ? Constantes.NOMBRE_FICHERO_DEFECTO : args[1].trim();

        int numTransferenciasEsperadas;
        int numHilos;
        try {
            numTransferenciasEsperadas = Integer.parseInt(args[2].trim());
            numHilos = Integer.parseInt(args[3].trim());
            if (numTransferenciasEsperadas < 0 || numHilos <= 0) {
                System.exit(Constantes.COD_ERROR_ARGUMENTOS);
            }
        } catch (NumberFormatException e) {
            System.exit(Constantes.COD_ERROR_ARGUMENTOS);
            return;
        }

        Properties props = cargarPropiedades();
        String delimitador = props.getProperty("delimitador", Constantes.DELIMITADOR_DEFECTO);
        String nombreBloqueo = props.getProperty("archivo.bloqueo", Constantes.ARCHIVO_BLOQUEO_DEFECTO);
        String nombreInternas = props.getProperty("archivo.internas", Constantes.ARCHIVO_INTERNAS_DEFECTO);
        String nombreExternas = props.getProperty("archivo.externas", Constantes.ARCHIVO_EXTERNAS_DEFECTO);
        String nombreSinSaldo = props.getProperty("archivo.sin.saldo", Constantes.ARCHIVO_SIN_SALDO_DEFECTO);

        File directorio = new File(ruta);
        File ficheroTransferencias = new File(directorio, nombreFichero);
        File ficheroBloqueo = new File(directorio, nombreBloqueo);

        System.out.println("Buscando fichero en: " + ficheroTransferencias.getAbsolutePath());
        System.out.println("Buscando bloqueo en: " + ficheroBloqueo.getAbsolutePath());
        System.out.println("Esperando a que llegue el fichero de transferencias...");

        // Solo se inicia la lectura cuando el fichero existe y ya no está presente el archivo de bloqueo
        while (true) {
            if (ficheroTransferencias.exists() && ficheroTransferencias.isFile() && !ficheroBloqueo.exists()) {
                System.out.println("Ya llegó el fichero de transferencias...");
                break;
            }
            try {
                Thread.sleep(Constantes.RETARDO_COMPROBACION_FICHERO_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.exit(Constantes.COD_ERROR_SUBPROCESO);
            }
        }

        System.out.println("Procesando el fichero de transferencias...");

        Deque<Transferencia> colaTransferencias = new ArrayDeque<>();
        try {
            leerFicheroAMemoria(ficheroTransferencias, delimitador, numTransferenciasEsperadas, colaTransferencias);
        } catch (IllegalArgumentException e) {
            System.out.println("Procesado el fichero de transferencias");
            System.out.println();
            System.out.println("El fichero de transferencias tiene un formato erróneo");
            System.exit(Constantes.COD_ERROR_FORMATO);
        } catch (IOException e) {
            System.exit(Constantes.COD_ERROR_IO);
        }

        int totalLeidas = colaTransferencias.size();
        double saldoInicial = Math.round((generarFactorSaldo() * totalLeidas) * 100.0) / 100.0;
        SaldoCuenta saldoEmpresa = new SaldoCuenta(saldoInicial);

        if (!directorio.exists() && !directorio.mkdirs()) {
            System.exit(Constantes.COD_ERROR_IO);
        }

        File fileInternas = new File(directorio, nombreInternas);
        File fileExternas = new File(directorio, nombreExternas);
        File fileSinSaldo = new File(directorio, nombreSinSaldo);

        // Monitor compartido para coordinar la escritura en los ficheros de salida desde distintos hilos
        Object lockEscritura = new Object();
        List<ProcesadorTransferencias> trabajadores = new ArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(numHilos);

        try (BufferedWriter bwInternas = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(fileInternas), StandardCharsets.UTF_8));
             BufferedWriter bwExternas = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(fileExternas), StandardCharsets.UTF_8));
             BufferedWriter bwSinSaldo = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(fileSinSaldo), StandardCharsets.UTF_8))) {

            for (int i = 1; i <= numHilos; i++) {
                ProcesadorTransferencias tarea = new ProcesadorTransferencias(
                        colaTransferencias, saldoEmpresa, bwInternas, bwExternas, bwSinSaldo,
                        lockEscritura, new EstadisticasHilo(i));
                trabajadores.add(tarea);
                executor.submit(tarea);
            }

            // Se cierra la admisión de nuevas tareas y se espera a que concluyan las ya enviadas
            executor.shutdown();
            boolean terminado = executor.awaitTermination(1, TimeUnit.MINUTES);
            if (!terminado) {
                executor.shutdownNow();
            }

            bwInternas.flush();
            bwExternas.flush();
            bwSinSaldo.flush();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
            System.exit(Constantes.COD_ERROR_SUBPROCESO);
        } catch (IOException e) {
            executor.shutdownNow();
            System.exit(Constantes.COD_ERROR_IO);
        }

        System.out.println("Procesado el fichero de transferencias");
        imprimirResumen(saldoInicial, saldoEmpresa.getSaldoActual(), trabajadores);
        System.exit(Constantes.COD_EXITO);
    }

    /*
     * Lee y valida las líneas del fichero de transferencias cargándolas en la cola en memoria.
     * Parámetros: fichero - archivo de entrada, delimitador - carácter separador de campos,
     * esperadas - número de transferencias esperadas, destinoCola - cola donde se guardan las transferencias.
     * Devuelve: void (lanza IllegalArgumentException si alguna línea o el total no cumplen el formato esperado).
     */
    private static void leerFicheroAMemoria(
            File fichero, String delimitador, int esperadas, Deque<Transferencia> destinoCola) throws IOException {

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(fichero), StandardCharsets.UTF_8))) {

            String linea;
            int lineasNoVacias = 0;

            while ((linea = reader.readLine()) != null) {
                String limpia = linea.trim();
                if (limpia.isEmpty()) {
                    continue;
                }
                lineasNoVacias++;

                // Pattern.quote evita que caracteres especiales del delimitador se interpreten como expresión regular
                String[] partes = limpia.split(Pattern.quote(delimitador), -1);
                if (partes.length != 2) {
                    throw new IllegalArgumentException();
                }

                String cuenta = partes[0].trim();
                // Comprueba que la cuenta tenga 9 dígitos y empiece por 1 (interna) o 2 (externa)
                if (!cuenta.matches("^[12][0-9]{8}$")) {
                    throw new IllegalArgumentException();
                }

                double importe;
                try {
                    importe = Double.parseDouble(partes[1].trim());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException();
                }

                if (importe < 0) {
                    throw new IllegalArgumentException();
                }

                destinoCola.addLast(new Transferencia(cuenta, importe));
            }

            if (esperadas > 0 && lineasNoVacias != esperadas) {
                throw new IllegalArgumentException();
            }
        }
    }

    /*
     * Genera un factor aleatorio dentro del rango configurado para calcular el saldo inicial.
     * Parámetros: ninguno.
     * Devuelve: factor redondeado a dos decimales de tipo double.
     */
    private static double generarFactorSaldo() {
        double factor = ThreadLocalRandom.current().nextDouble(
                Constantes.SALDO_FACTOR_MIN, Constantes.SALDO_FACTOR_MAX);
        return Math.round(factor * 100.0) / 100.0;
    }

    /*
     * Acumula los datos de todos los hilos y muestra por consola el resumen general y el de cada hilo.
     * Parámetros: saldoInicial - saldo de partida de la cuenta, saldoFinal - saldo restante tras procesar,
     * trabajadores - lista de procesadores ejecutados.
     * Devuelve: void.
     */
    private static void imprimirResumen(
            double saldoInicial, double saldoFinal, List<ProcesadorTransferencias> trabajadores) {

        int totalProcesadas = 0;
        int totalInternas = 0;
        int totalExternas = 0;
        int totalSinSaldo = 0;
        int totalPagadas = 0;
        double importeTotalProcesado = 0.0;
        double importeTotalPagado = 0.0;

        for (ProcesadorTransferencias t : trabajadores) {
            EstadisticasHilo s = t.getEstadisticas();
            totalProcesadas += s.getTotalProcesadas();
            totalInternas += s.getInternasProcesadas();
            totalExternas += s.getExternasProcesadas();
            totalSinSaldo += s.getSinSaldoProcesadas();
            totalPagadas += s.getPagadas();
            importeTotalProcesado += s.getImporteTotalProcesado();
            importeTotalPagado += s.getImporteTotalPagado();
        }

        System.out.println();
        System.out.println("Resumen del procesamiento general:");
        System.out.printf(Locale.US, "Saldo inicial de la cuenta: %.2f%n", saldoInicial);
        System.out.println("Número de transferencias procesadas: " + totalProcesadas);
        System.out.println("Número de transferencias internas: " + totalInternas);
        System.out.println("Número de transferencias externas: " + totalExternas);
        System.out.println("Número de transferencias sin saldo: " + totalSinSaldo);
        System.out.println("Número de transferencias pagadas: " + totalPagadas);
        System.out.printf(Locale.US, "Importe total de las transferencias procesadas: %.2f%n", importeTotalProcesado);
        System.out.printf(Locale.US, "Importe total de las transferencias pagadas: %.2f%n", importeTotalPagado);
        System.out.printf(Locale.US, "Saldo final de la cuenta: %.2f%n", saldoFinal);

        for (ProcesadorTransferencias t : trabajadores) {
            EstadisticasHilo s = t.getEstadisticas();
            System.out.println();
            System.out.println("Resumen del procesamiento del procesador " + s.getIdHilo() + " (hilo " + s.getIdHilo() + "):");
            System.out.println("Número de transferencias procesadas: " + s.getTotalProcesadas());
            System.out.println("Número de transferencias internas: " + s.getInternasProcesadas());
            System.out.println("Número de transferencias externas: " + s.getExternasProcesadas());
            System.out.println("Número de transferencias sin saldo: " + s.getSinSaldoProcesadas());
            System.out.println("Número de transferencias pagadas: " + s.getPagadas());
            System.out.printf(Locale.US, "Importe de las transferencias procesadas: %.2f%n", s.getImporteTotalProcesado());
            System.out.printf(Locale.US, "Importe total de las transferencias pagadas: %.2f%n", s.getImporteTotalPagado());
        }
    }

    /*
     * Carga las propiedades configurables desde el archivo de propiedades si existe.
     * Parámetros: ninguno.
     * Devuelve: objeto Properties con la configuración cargada.
     */
    private static Properties cargarPropiedades() {
        Properties props = new Properties();
        File f = new File(Constantes.FICHERO_PROPIEDADES);
        if (f.exists() && f.isFile()) {
            try (FileInputStream fis = new FileInputStream(f)) {
                props.load(fis);
            } catch (IOException ignored) {
            }
        }
        return props;
    }
}