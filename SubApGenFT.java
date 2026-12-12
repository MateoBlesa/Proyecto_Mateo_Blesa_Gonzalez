package com.banco.nominas.gen;

import com.banco.nominas.config.Constantes;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;

/*
 * Subaplicación encargada de generar el fichero de transferencias en formato delimitado,
 * empleando un archivo de bloqueo para evitar lecturas prematuras mientras se escribe.
 * Parámetros: recibe por entrada estándar (System.in) la ruta, el nombre del fichero y el número
 * de transferencias a generar; además consulta el archivo de propiedades si está disponible.
 * Salidas: crea el fichero de transferencias en el directorio indicado y finaliza con un código
 * de estado que refleja el éxito o el tipo de error ocurrido.
 */
public class SubApGenFT {

    /*
     * Ejecuta el flujo de generación: lee parámetros, espera un intervalo inicial aleatorio,
     * simula un posible fallo aleatorio, crea el bloqueo, escribe las transferencias y retira el bloqueo.
     * Parámetros: args - argumentos de línea de comandos (no se utilizan).
     * Devuelve: void (concluye mediante System.exit con el código de resultado).
     */
    public static void main(String[] args) {
        System.out.println("GEN: arrancando SubApGenFT...");

        Properties props = cargarPropiedades();
        String delimitador = props.getProperty("delimitador", Constantes.DELIMITADOR_DEFECTO);
        String nombreBloqueo = props.getProperty("archivo.bloqueo", Constantes.ARCHIVO_BLOQUEO_DEFECTO);

        String ruta;
        String nombreFichero;
        int numTransferencias;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            String lineaRuta = reader.readLine();
            String lineaNombre = reader.readLine();
            String lineaNum = reader.readLine();

            if (lineaRuta == null || lineaNombre == null || lineaNum == null) {
                System.out.println("GEN: parametros nulos en entrada estandar.");
                System.exit(Constantes.COD_ERROR_ARGUMENTOS);
            }

            ruta = lineaRuta.trim().isEmpty() ? Constantes.RUTA_FICHERO_DEFECTO : lineaRuta.trim();
            nombreFichero = lineaNombre.trim().isEmpty() ? Constantes.NOMBRE_FICHERO_DEFECTO : lineaNombre.trim();
            numTransferencias = Integer.parseInt(lineaNum.trim());

            if (numTransferencias < 0) {
                System.out.println("GEN: numero de transferencias negativo.");
                System.exit(Constantes.COD_ERROR_ARGUMENTOS);
            }
        } catch (NumberFormatException e) {
            System.out.println("GEN: error al parsear numero de transferencias.");
            System.exit(Constantes.COD_ERROR_ARGUMENTOS);
            return;
        } catch (IOException e) {
            System.out.println("GEN: error de E/S leyendo parametros.");
            System.exit(Constantes.COD_ERROR_IO);
            return;
        }

        System.out.println("GEN: datos leidos -> " + ruta + " / " + nombreFichero + " / " + numTransferencias);

        int segundosEspera = ThreadLocalRandom.current().nextInt(
                Constantes.ESPERA_INICIAL_MIN_SEG, Constantes.ESPERA_INICIAL_MAX_SEG + 1);
        try {
            Thread.sleep(segundosEspera * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.exit(Constantes.COD_ERROR_IO);
        }

        // Si el sorteo está dentro del umbral configurado, se simula un error de generación y se finaliza
        int sorteo = ThreadLocalRandom.current().nextInt(1, 101);
        System.out.println("GEN: sorteo = " + sorteo);
        if (sorteo <= Constantes.UMBRAL_ERROR_GENERACION) {
            System.exit(Constantes.COD_ERROR_GENERACION_ALEATORIO);
        }

        File directorio = new File(ruta);
        if (!directorio.exists() && !directorio.mkdirs()) {
            System.out.println("GEN: no se pudo crear o acceder al directorio.");
            System.exit(Constantes.COD_ERROR_IO);
        }

        File ficheroTransferencias = new File(directorio, nombreFichero);
        File ficheroBloqueo = new File(directorio, nombreBloqueo);

        // Si el fichero ya existe previamente, se termina con éxito sin sobrescribirlo
        if (ficheroTransferencias.exists()) {
            System.out.println("GEN: el fichero ya existe, saliendo con exito.");
            System.exit(Constantes.COD_EXITO);
        }

        boolean bloqueoCreado = false;
        int codigoSalida = Constantes.COD_EXITO;

        try {
            System.out.println("GEN: creando bloqueo en " + ficheroBloqueo.getAbsolutePath());
            bloqueoCreado = ficheroBloqueo.createNewFile();
            if (!bloqueoCreado && !ficheroBloqueo.exists()) {
                throw new IOException("No se pudo crear el archivo de bloqueo.");
            }

            try (BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(ficheroTransferencias), StandardCharsets.UTF_8))) {

                for (int i = 0; i < numTransferencias; i++) {
                    String linea = String.format(
                            Locale.US, "%s%s%.2f", generarCuentaAleatoria(), delimitador, generarImporteAleatorio());
                    writer.write(linea);
                    writer.newLine();

                    if (i < numTransferencias - 1) {
                        Thread.sleep(Constantes.PAUSA_ENTRE_TRANSFERENCIAS_MS);
                    }
                }
                writer.flush();
            }

            System.out.println("GEN: terminado correctamente");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            borrarSilencioso(ficheroTransferencias);
            codigoSalida = Constantes.COD_ERROR_IO;
        } catch (IOException e) {
            System.out.println("GEN: error de E/S escribiendo ficheros: " + e.getMessage());
            borrarSilencioso(ficheroTransferencias);
            codigoSalida = Constantes.COD_ERROR_IO;
        } finally {
            // Se elimina el archivo de bloqueo antes de terminar el subproceso
            if (bloqueoCreado || ficheroBloqueo.exists()) {
                borrarSilencioso(ficheroBloqueo);
                System.out.println("GEN: bloqueo eliminado? " + !ficheroBloqueo.exists());
            }
        }

        System.exit(codigoSalida);
    }

    /*
     * Genera un número de cuenta de nueve dígitos que comienza aleatoriamente por 1 o por 2.
     * Parámetros: ninguno.
     * Devuelve: cadena con el número de cuenta generado.
     */
    private static String generarCuentaAleatoria() {
        int primerDigito = ThreadLocalRandom.current().nextInt(1, 3);
        long resto = ThreadLocalRandom.current().nextLong(Constantes.CUENTA_MIN, Constantes.CUENTA_MAX + 1);
        return primerDigito + String.valueOf(resto);
    }

    /*
     * Genera un importe aleatorio de nómina dentro del rango establecido, redondeado a dos decimales.
     * Parámetros: ninguno.
     * Devuelve: importe aleatorio de tipo double.
     */
    private static double generarImporteAleatorio() {
        double valor = ThreadLocalRandom.current().nextDouble(
                Constantes.IMPORTE_NOMINA_MIN, Constantes.IMPORTE_NOMINA_MAX);
        return Math.round(valor * 100.0) / 100.0;
    }

    /*
     * Carga las propiedades configurables desde el archivo de propiedades si existe en el directorio de trabajo.
     * Parámetros: ninguno.
     * Devuelve: objeto Properties con los valores cargados (vacío si no se encuentra el archivo).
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

    /*
     * Elimina el archivo indicado si existe, sin interrumpir la ejecución si no puede borrarse.
     * Parámetros: f - archivo que se desea eliminar.
     * Devuelve: void.
     */
    private static void borrarSilencioso(File f) {
        if (f != null && f.exists()) {
            f.delete();
        }
    }
}