package generacion;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;

import comun.Constantes;

/**
 * Sub-aplicación encargada de generar el fichero de transferencias de nómina.
 * Recibe por entrada estándar (stdin) la ruta, el nombre del fichero y el
 * número de transferencias; produce el fichero CSV en disco y un código de
 * salida indicando el resultado.
 */

public class SubApGenFT {

	private final Random random = new Random();

	// Punto de entrada de SubApGenFT. Lee los parámetros por entrada estándar y
	// ejecuta la generación.
	public static void main(String[] args) {
		System.setOut(new java.io.PrintStream(System.out, true, java.nio.charset.StandardCharsets.UTF_8));
		System.setErr(new java.io.PrintStream(System.err, true, java.nio.charset.StandardCharsets.UTF_8));
		SubApGenFT app = new SubApGenFT();
		int codigoSalida = app.ejecutar();
		System.exit(codigoSalida);
	}

	/**
	 * Coordina la lectura de parámetros, esperas, simulación de fallo, bloqueo y
	 * escritura del fichero.
	 *
	 * @return código de salida definido en Constantes según el resultado de la
	 *         ejecución
	 */
	public int ejecutar() {
		String ruta;
		String nombreFichero;
		int numTransferencias;

		// Se lee desde System.in en UTF-8 para mantener coherencia con el proceso padre
		// (ApPrinc).
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

			String lineaRuta = reader.readLine();
			String lineaNombre = reader.readLine();
			String lineaNum = reader.readLine();

			if (lineaRuta == null || lineaNombre == null || lineaNum == null) {
				System.err.println("Error: faltan parámetros en la entrada estándar.");
				return Constantes.EXIT_GEN_ERROR_PARAMETROS;
			}

			ruta = lineaRuta.trim().isEmpty() ? Constantes.RUTA_DEFECTO : lineaRuta.trim();
			nombreFichero = lineaNombre.trim().isEmpty() ? Constantes.NOMBRE_FICHERO_DEFECTO : lineaNombre.trim();
			numTransferencias = Integer.parseInt(lineaNum.trim());

			if (numTransferencias < 0) {
				System.err.println("Error: el número de transferencias no puede ser negativo.");
				return Constantes.EXIT_GEN_ERROR_PARAMETROS;
			}
		} catch (NumberFormatException e) {
			System.err.println("Error: el número de transferencias debe ser un entero válido.");
			return Constantes.EXIT_GEN_ERROR_PARAMETROS;
		} catch (IOException e) {
			System.err.println("Error de E/S al leer parámetros: " + e.getMessage());
			return Constantes.EXIT_GEN_ERROR_IO;
		}

		// Espera aleatoria entre 1 y 5 segundos antes de intentar generar el fichero.
		int esperaInicial = Constantes.ESPERA_MIN_GENERACION
				+ random.nextInt(Constantes.ESPERA_MAX_GENERACION - Constantes.ESPERA_MIN_GENERACION + 1);
		if (!dormir(esperaInicial)) {
			return Constantes.EXIT_GEN_ERROR_IO;
		}

		// Simulación de error en la generación con un 30% de probabilidad (valores de 1
		// a 100).
		int sorteoError = random.nextInt(Constantes.PROBABILIDAD_MAXIMA) + 1;
		if (sorteoError <= Constantes.UMBRAL_ERROR_GENERACION) {
			System.err.println("Error simulado al generar el fichero de transferencias (sorteo=" + sorteoError + ").");
			return Constantes.EXIT_GEN_ERROR_SIMULADO;
		}

		Properties props = cargarPropiedades();
		String nombreBloqueo = props.getProperty(Constantes.CLAVE_FICHERO_BLOQUEO, "transferencias.bloqueo").trim();
		String delimitador = props.getProperty(Constantes.CLAVE_DELIMITADOR, Constantes.DELIMITADOR_DEFECTO);

		Path directorio = Paths.get(ruta);
		Path ficheroTransferencias = directorio.resolve(nombreFichero);
		Path ficheroBloqueo = directorio.resolve(nombreBloqueo);

		try {
			// Asegura que el directorio destino exista antes de crear bloqueo y fichero.
			Files.createDirectories(directorio);

			// Solo se genera el fichero de transferencias si aún no existe.
			if (Files.exists(ficheroTransferencias)) {
				System.out.println("El fichero de transferencias ya existe: " + ficheroTransferencias);
				return Constantes.EXIT_GEN_OK;
			}

			// Se crea el fichero de bloqueo justo antes de empezar a crear el fichero de
			// transferencias.
			Files.createFile(ficheroBloqueo);

			try (BufferedWriter writer = new BufferedWriter(
					new OutputStreamWriter(Files.newOutputStream(ficheroTransferencias), StandardCharsets.UTF_8))) {

				for (int i = 0; i < numTransferencias; i++) {
					String linea = generarLineaTransferencia(delimitador);
					writer.write(linea);
					writer.newLine();
					writer.flush();

					// Pausa de 10 ms entre cada transferencia generada.
					if (i < numTransferencias - 1 && !dormir(Constantes.ESPERA_ENTRE_TRANSFERENCIAS)) {
						eliminarBloqueoSilencioso(ficheroBloqueo);
						return Constantes.EXIT_GEN_ERROR_IO;
					}
				}
			}

			// Al terminar de generar el fichero, se elimina el bloqueo para liberar a
			// SubApProcFT.
			Files.deleteIfExists(ficheroBloqueo);
			System.out.println("Fichero de transferencias generado correctamente en: " + ficheroTransferencias);
			return Constantes.EXIT_GEN_OK;
		} catch (IOException e) {
			eliminarBloqueoSilencioso(ficheroBloqueo);
			System.err.println("Error de E/S durante la generación del fichero: " + e.getMessage());
			return Constantes.EXIT_GEN_ERROR_IO;
		}

	}

	/**
	 * Carga el archivo de propiedades si existe; si no, devuelve un objeto
	 * Properties vacío.
	 *
	 * @return propiedades cargadas desde transferencias.properies
	 */
	private Properties cargarPropiedades() {
		Properties props = new Properties();
		Path rutaProps = Paths.get(Constantes.RUTA_PROPERTIES);
		if (Files.exists(rutaProps)) {
			try (FileInputStream fis = new FileInputStream(rutaProps.toFile());
					InputStreamReader isr = new InputStreamReader(fis, StandardCharsets.UTF_8)) {
				props.load(isr);
			} catch (IOException e) {
				System.err.println(
						"Aviso: no se pudo leer " + Constantes.RUTA_PROPERTIES + ", se usarán valores por defecto.");
			}
		}
		return props;
	}

	/**
	 * Genera una línea con cuenta de 9 dígitos (iniciada en 1 o 2) e importe entre
	 * 1500 y 3000.
	 *
	 * @param delimitador separador entre la cuenta y el importe
	 * @return cadena formateada con una transferencia
	 */
	private String generarLineaTransferencia(String delimitador) {
		int primerDigito = random.nextBoolean() ? Constantes.DIGITO_CUENTA_INTERNA : Constantes.DIGITO_CUENTA_EXTERNA;
		int restoCuenta = Constantes.RESTO_CUENTA_MIN
				+ random.nextInt(Constantes.RESTO_CUENTA_MAX - Constantes.RESTO_CUENTA_MIN + 1);
		String cuenta = primerDigito + String.valueOf(restoCuenta);

		double importe = Constantes.IMPORTE_TRANSFERENCIA_MIN
				+ (random.nextDouble() * (Constantes.IMPORTE_TRANSFERENCIA_MAX - Constantes.IMPORTE_TRANSFERENCIA_MIN));
		// Se redondea a dos decimales de forma explícita para mantener coherencia con
		// el formato escrito.
		importe = Math.round(importe * 100.0) / 100.0;

		return String.format(Locale.US, "%s%s%.2f", cuenta, delimitador, importe);
	}

	/**
	 * Pausa el hilo actual durante el número de milisegundos indicado.
	 *
	 * @param milis tiempo de espera en milisegundos
	 * @return true si completó la espera, false si el hilo fue interrumpido
	 */
	private boolean dormir(int milis) {
		try {
			Thread.sleep(milis);
			return true;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/**
	 * Intenta eliminar el fichero de bloqueo sin propagar excepciones secundarias.
	 *
	 * @param ficheroBloqueo ruta del fichero de bloqueo a eliminar
	 */
	private void eliminarBloqueoSilencioso(Path ficheroBloqueo) {
		try {
			Files.deleteIfExists(ficheroBloqueo);
		} catch (IOException ignored) {
			// Se ignora para no ocultar el error principal.
		}
	}

}
