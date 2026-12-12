package com.banco.nominas.config;

/*
 * Reúne las constantes de configuración, valores por defecto, parámetros de simulación
 * y códigos de salida utilizados por las distintas clases del proyecto.
 * Parámetros: no recibe parámetros (solo contiene constantes estáticas).
 * Salidas: valores constantes compartidos por las aplicaciones del sistema.
 */
public final class Constantes {

    public static final String NOMBRE_FICHERO_DEFECTO = "transfer_data";
    public static final String RUTA_FICHERO_DEFECTO = "./";
    public static final String DELIMITADOR_DEFECTO = ";";
    public static final String FICHERO_PROPIEDADES = "transferencias.properties";

    public static final String ARCHIVO_INTERNAS_DEFECTO = "transferencias_internas.txt";
    public static final String ARCHIVO_EXTERNAS_DEFECTO = "transferencias_externas.txt";
    public static final String ARCHIVO_SIN_SALDO_DEFECTO = "transferencias_sin_saldo.txt";
    public static final String ARCHIVO_BLOQUEO_DEFECTO = "transferencias.bloqueo";

    public static final int ESPERA_INICIAL_MIN_SEG = 1;
    public static final int ESPERA_INICIAL_MAX_SEG = 5;
    public static final int UMBRAL_ERROR_GENERACION = 30;
    public static final long PAUSA_ENTRE_TRANSFERENCIAS_MS = 10L;
    public static final double IMPORTE_NOMINA_MIN = 1500.00;
    public static final double IMPORTE_NOMINA_MAX = 3000.00;
    public static final long CUENTA_MIN = 10000000L;
    public static final long CUENTA_MAX = 99999999L;

    public static final double SALDO_FACTOR_MIN = 1500.00;
    public static final double SALDO_FACTOR_MAX = 2700.00;
    public static final long RETARDO_VALIDACION_INTERNA_MS = 1000L;
    public static final long RETARDO_COMPROBACION_FICHERO_MS = 1000L;

    public static final int COD_EXITO = 0;
    public static final int COD_ERROR_GENERACION_ALEATORIO = 1;
    public static final int COD_ERROR_IO = 2;
    public static final int COD_ERROR_ARGUMENTOS = 3;
    public static final int COD_ERROR_FORMATO = 4;
    public static final int COD_ERROR_SUBPROCESO = -1;

    public static final String CHARSET_UTF8 = "UTF-8";

    /*
     * Constructor privado para evitar que se creen instancias de esta clase de constantes.
     * Parámetros: ninguno.
     * Devuelve: nada (constructor privado).
     */
    private Constantes() {
    }
}