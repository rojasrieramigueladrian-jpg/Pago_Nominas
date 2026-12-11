package comun;

/**
 * Clase de utilidades que centraliza las constantes de configuración, valores
 * por defecto, rangos aleatorios y códigos de salida de las aplicaciones. No
 * recibe parámetros de entrada ni produce salidas directas por sí misma.
 */

public class Constantes {

	// Aquí hago un constructor privado para evitar que se instancie la clase
	private Constantes() {
	}

	// Fichero de propiedades y claves
	public static final String RUTA_PROPERTIES = "transferencias.properies";
	public static final String CLAVE_FICHERO_INTERNAS = "fichero.internas";
	public static final String CLAVE_FICHERO_EXTERNAS = "fichero.externas";
	public static final String CLAVE_FICHERO_SIN_SALDO = "fichero.sin_saldo";
	public static final String CLAVE_FICHERO_BLOQUEO = "fichero.bloqueo";
	public static final String CLAVE_DELIMITADOR = "delimitador";

	// Valores por defecto y codificación
	public static final String NOMBRE_FICHERO_DEFECTO = "transfer_data";
	public static final String RUTA_DEFECTO = "./";
	public static final String DELIMITADOR_DEFECTO = ";";
	public static final String CHARSET_UTF8 = "UTF-8";

	// Tiempos de espera (milisegundos)
	public static final int ESPERA_MIN_GENERACION = 1000;
	public static final int ESPERA_MAX_GENERACION = 5000;
	public static final int ESPERA_ENTRE_TRANSFERENCIAS = 10;
	public static final int ESPERA_COMPROBACION_FICHERO = 1000;
	public static final int RETARDO_TRANSFERENCIA_INTERNA = 1000;

	// Reglas de generación y saldo
	public static final int PROBABILIDAD_MAXIMA = 100;
	public static final int UMBRAL_ERROR_GENERACION = 30;
	public static final int DIGITO_CUENTA_INTERNA = 1;
	public static final int DIGITO_CUENTA_EXTERNA = 2;
	public static final int RESTO_CUENTA_MIN = 10000000;
	public static final int RESTO_CUENTA_MAX = 99999999;
	public static final double IMPORTE_TRANSFERENCIA_MIN = 1500.0;
	public static final double IMPORTE_TRANSFERENCIA_MAX = 3000.0;
	public static final double SALDO_FACTOR_MIN = 1500.0;
	public static final double SALDO_FACTOR_MAX = 2700.0;

	// Códigos de salida de ApPrinc
	public static final int EXIT_APPRINC_OK = 0;
	public static final int EXIT_APPRINC_ERROR_PROC = -1;
	public static final int EXIT_APPRINC_ERROR_GEN = -2;
	public static final int EXIT_APPRINC_ERROR_IO = -3;

	// Códigos de salida de SubApGenFT
	public static final int EXIT_GEN_OK = 0;
	public static final int EXIT_GEN_ERROR_SIMULADO = 1;
	public static final int EXIT_GEN_ERROR_IO = 2;
	public static final int EXIT_GEN_ERROR_PARAMETROS = 3;

	// Códigos de salida de SubApProcFT
	public static final int EXIT_PROC_OK = 0;
	public static final int EXIT_PROC_ERROR_PARAMETROS = 1;
	public static final int EXIT_PROC_ERROR_FORMATO = 2;
	public static final int EXIT_PROC_ERROR_IO = 3;
}
