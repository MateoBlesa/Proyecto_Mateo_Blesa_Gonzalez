package com.banco.nominas.principal;

import com.banco.nominas.config.Constantes;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/*
 * Clase principal que coordina la ejecución completa del proceso de pago de nóminas.
 * Parámetros: no recibe parámetros por línea de comandos; solicita los datos necesarios por consola.
 * Salidas: muestra el avance y el resumen del procesamiento en consola, y finaliza con un código de estado
 * (0 si el proceso concluye correctamente o un código de error definido en Constantes si ocurre algún fallo).
 */
public class ApPrinc {

    /*
     * Solicita los parámetros de ejecución al usuario, lanza en paralelo el subproceso procesador
     * y el subproceso generador, supervisa su estado y espera a que concluya el procesamiento.
     * Parámetros: args - argumentos de línea de comandos (no se emplean en este punto de entrada).
     * Devuelve: void (termina la aplicación mediante System.exit con el código correspondiente).
     */
    public static void main(String[] args) {
        String nombreFichero;
        String ruta;
        int numTransferencias;
        int numHilos;

        try (BufferedReader consola = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            System.out.print("Nombre del fichero de transferencias que se va a generar: ");
            String entradaNombre = consola.readLine();
            nombreFichero = (entradaNombre == null || entradaNombre.trim().isEmpty())
                    ? Constantes.NOMBRE_FICHERO_DEFECTO
                    : entradaNombre.trim();

            System.out.print("Ubicación donde se creará: ");
            String entradaRuta = consola.readLine();
            ruta = (entradaRuta == null || entradaRuta.trim().isEmpty())
                    ? Constantes.RUTA_FICHERO_DEFECTO
                    : entradaRuta.trim();

            System.out.print("Número de transferencias a generar: ");
            numTransferencias = Integer.parseInt(consola.readLine().trim());

            System.out.print("Número de hilos que procesarán el fichero: ");
            numHilos = Integer.parseInt(consola.readLine().trim());

            if (numTransferencias < 0 || numHilos <= 0) {
                System.out.println("Error: el número de transferencias debe ser >= 0 y el número de hilos debe ser > 0.");
                System.exit(Constantes.COD_ERROR_ARGUMENTOS);
            }
        } catch (NumberFormatException | NullPointerException e) {
            System.out.println("Error: debe introducir valores numéricos válidos.");
            System.exit(Constantes.COD_ERROR_ARGUMENTOS);
            return;
        } catch (IOException e) {
            System.exit(Constantes.COD_ERROR_IO);
            return;
        }

        String javaBin = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        String classpath = resolverClasspath();

        Process procesoProc = null;
        Process procesoGen = null;

        try {
            List<String> cmdProc = new ArrayList<>();
            cmdProc.add(javaBin);
            cmdProc.add("-Dfile.encoding=" + Constantes.CHARSET_UTF8);
            cmdProc.add("-cp");
            cmdProc.add(classpath);
            cmdProc.add("com.banco.nominas.proc.SubApProcFT");
            cmdProc.add(ruta);
            cmdProc.add(nombreFichero);
            cmdProc.add(String.valueOf(numTransferencias));
            cmdProc.add(String.valueOf(numHilos));

            ProcessBuilder pbProc = new ProcessBuilder(cmdProc);
            pbProc.redirectErrorStream(true);
            procesoProc = pbProc.start();

            final Process procRef = procesoProc;
            Thread lectorProc = new Thread(() -> leerFlujo(procRef));
            lectorProc.start();

            List<String> cmdGen = new ArrayList<>();
            cmdGen.add(javaBin);
            cmdGen.add("-Dfile.encoding=" + Constantes.CHARSET_UTF8);
            cmdGen.add("-cp");
            cmdGen.add(classpath);
            cmdGen.add("com.banco.nominas.gen.SubApGenFT");

            ProcessBuilder pbGen = new ProcessBuilder(cmdGen);
            pbGen.redirectErrorStream(true);
            procesoGen = pbGen.start();

            try (BufferedWriter writerGen = new BufferedWriter(
                    new OutputStreamWriter(procesoGen.getOutputStream(), StandardCharsets.UTF_8))) {
                writerGen.write(ruta);
                writerGen.newLine();
                writerGen.write(nombreFichero);
                writerGen.newLine();
                writerGen.write(String.valueOf(numTransferencias));
                writerGen.newLine();
                writerGen.flush();
            }

            leerFlujo(procesoGen);
            int codigoGen = procesoGen.waitFor();

            if (codigoGen != Constantes.COD_EXITO) {
                System.out.println("Error al generar el fichero de transferencias");
                detenerProceso(procesoProc);
                lectorProc.join(2000L);
                System.exit(Constantes.COD_ERROR_SUBPROCESO);
            }

            int codigoProc = procesoProc.waitFor();
            lectorProc.join();

            if (codigoProc != Constantes.COD_EXITO) {
                System.exit(Constantes.COD_ERROR_SUBPROCESO);
            }

            System.exit(Constantes.COD_EXITO);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            detenerProceso(procesoGen);
            detenerProceso(procesoProc);
            System.exit(Constantes.COD_ERROR_SUBPROCESO);
        } catch (IOException e) {
            detenerProceso(procesoGen);
            detenerProceso(procesoProc);
            System.exit(Constantes.COD_ERROR_IO);
        }
    }

    /*
     * Obtiene la ruta real de compilación de ApPrinc y la combina con el classpath activo
     * para garantizar que los subprocesos encuentren todas las clases compiladas.
     * Parámetros: ninguno.
     * Devuelve: cadena con el classpath completo para lanzar los subprocesos.
     */
    private static String resolverClasspath() {
        String sep = File.pathSeparator;
        List<String> partes = new ArrayList<>();

        try {
            Path rutaClase = Paths.get(ApPrinc.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            partes.add(rutaClase.toString());
        } catch (URISyntaxException | NullPointerException ignored) {
        }

        String cpActual = System.getProperty("java.class.path");
        if (cpActual != null && !cpActual.trim().isEmpty()) {
            partes.add(cpActual.trim());
        }

        partes.add("bin");
        partes.add(".");

        return String.join(sep, partes);
    }

    /*
     * Lee línea a línea el flujo de salida de un subproceso y lo muestra por consola.
     * Parámetros: proceso - instancia del subproceso cuya salida se desea leer.
     * Devuelve: void.
     */
    private static void leerFlujo(Process proceso) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(proceso.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = reader.readLine()) != null) {
                System.out.println(linea);
            }
        } catch (IOException ignored) {
        }
    }

    /*
     * Finaliza de manera forzada un subproceso si continúa en ejecución.
     * Parámetros: proceso - instancia del subproceso que se debe detener.
     * Devuelve: void.
     */
    private static void detenerProceso(Process proceso) {
        if (proceso != null && proceso.isAlive()) {
            proceso.destroyForcibly();
        }
    }
}