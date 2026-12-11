package procesamiento;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import comun.Constantes;
import comun.Transferencia;

/**
 * Sub-aplicación que actúa como proceso demonio para procesar en paralelo el
 * fichero de transferencias. Recibe por argumentos de entrada la ruta, el
 * nombre del fichero, el número de transferencias y el número de hilos; genera
 * los tres ficheros de resultado y muestra el informe general y por hilo.
 */

public class SubApProcFT {

	private final Random random = new Random();

	/**
	 * Punto de entrada de SubApProcFT. Valida los argumentos recibidos y ejecuta el
	 * procesamiento.
	 *
	 * @param args argumentos: [0]=ruta, [1]=nombreFichero, [2]=numTransferencias,
	 *             [3]=numHilos
	 */
	public static void main(String[] args) {
		System.setOut(new java.io.PrintStream(System.out, true, java.nio.charset.StandardCharsets.UTF_8));
		System.setErr(new java.io.PrintStream(System.err, true, java.nio.charset.StandardCharsets.UTF_8));
		SubApProcFT app = new SubApProcFT();
		int codigoSalida = app.ejecutar(args);
		System.exit(codigoSalida);
	}

	/**
	 * Coordina la espera del fichero, su validación en memoria, la ejecución del
	 * pool de hilos y el informe final.
	 *
	 * @param args argumentos de entrada recibidos desde ApPrinc o línea de comandos
	 * @return código de salida definido en Constantes según el resultado
	 */
	public int ejecutar(String[] args) {

		if (args == null || args.length < 4) {
			System.err.println("Error: se requieren 4 argumentos (ruta, nombreFichero, numTransferencias, numHilos).");
			return Constantes.EXIT_PROC_ERROR_PARAMETROS;
		}

		String ruta = args[0].trim().isEmpty() ? Constantes.RUTA_DEFECTO : args[0].trim();
		String nombreFichero = args[1].trim().isEmpty() ? Constantes.NOMBRE_FICHERO_DEFECTO : args[1].trim();
		int numTransferenciasEsperadas;
		int numHilos;

		try {
			numTransferenciasEsperadas = Integer.parseInt(args[2].trim());
			numHilos = Integer.parseInt(args[3].trim());
			if (numTransferenciasEsperadas < 0 || numHilos <= 0) {
				System.err.println("Error: el número de transferencias debe ser >= 0 y el número de hilos > 0.");
				return Constantes.EXIT_PROC_ERROR_PARAMETROS;
			}
		} catch (NumberFormatException e) {
			System.err.println("Error: el número de transferencias y el número de hilos deben ser enteros válidos.");
			return Constantes.EXIT_PROC_ERROR_PARAMETROS;
		}

		Properties props = cargarPropiedades();
		String nombreInternas = props.getProperty(Constantes.CLAVE_FICHERO_INTERNAS, "transferencias_internas.txt")
				.trim();
		String nombreExternas = props.getProperty(Constantes.CLAVE_FICHERO_EXTERNAS, "transferencias_externas.txt")
				.trim();
		String nombreSinSaldo = props.getProperty(Constantes.CLAVE_FICHERO_SIN_SALDO, "transferencias_sin_saldo.txt")
				.trim();
		String nombreBloqueo = props.getProperty(Constantes.CLAVE_FICHERO_BLOQUEO, "transferencias.bloqueo").trim();
		String delimitador = props.getProperty(Constantes.CLAVE_DELIMITADOR, Constantes.DELIMITADOR_DEFECTO);

		Path directorio = Paths.get(ruta);
		Path ficheroTransferencias = directorio.resolve(nombreFichero);
		Path ficheroBloqueo = directorio.resolve(nombreBloqueo);

		System.out.println("Esperando a que llegue el fichero de transferencias...");

		// Espera activa en intervalos de 1 segundo hasta que exista el fichero y
		// desaparezca el bloqueo.
		while (!Files.exists(ficheroTransferencias) || Files.exists(ficheroBloqueo)) {
			try {
				Thread.sleep(Constantes.ESPERA_COMPROBACION_FICHERO);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return Constantes.EXIT_PROC_ERROR_IO;
			}
		}

		System.out.println("Ya llegó el fichero de transferencias...");
		System.out.println("Procesando el fichero de transferencias...");

		List<Transferencia> transferencias;
		try {
			transferencias = leerYValidarFichero(ficheroTransferencias, delimitador);
		} catch (IllegalArgumentException e) {
			System.err.println("El fichero de transferencias tiene un formato erróneo: " + e.getMessage());
			return Constantes.EXIT_PROC_ERROR_FORMATO;
		} catch (IOException e) {
			System.err.println("Error de E/S al leer el fichero de transferencias: " + e.getMessage());
			return Constantes.EXIT_PROC_ERROR_IO;
		}

		if (transferencias.isEmpty()) {
			System.err.println("El fichero de transferencias tiene un formato erróneo (está vacío).");
			return Constantes.EXIT_PROC_ERROR_FORMATO;
		}

		// Cálculo del saldo inicial aleatorio: aleatorio(1500, 2700) * nº
		// transferencias.
		int cantidadParaSaldo = numTransferenciasEsperadas > 0 ? numTransferenciasEsperadas : transferencias.size();
		double factorSaldo = Constantes.SALDO_FACTOR_MIN
				+ (random.nextDouble() * (Constantes.SALDO_FACTOR_MAX - Constantes.SALDO_FACTOR_MIN));
		factorSaldo = Math.round(factorSaldo * 100.0) / 100.0;
		double saldoInicial = Math.round((factorSaldo * cantidadParaSaldo) * 100.0) / 100.0;

		Path rutaInternas = directorio.resolve(nombreInternas);
		Path rutaExternas = directorio.resolve(nombreExternas);
		Path rutaSinSaldo = directorio.resolve(nombreSinSaldo);

		GestorCuenta gestor;
		try {
			gestor = new GestorCuenta(transferencias, saldoInicial, rutaInternas, rutaExternas, rutaSinSaldo,
					delimitador);
		} catch (IOException e) {
			System.err.println("Error al abrir los ficheros de salida: " + e.getMessage());
			return Constantes.EXIT_PROC_ERROR_IO;
		}

		// Se crea un pool fijo de hilos según el parámetro indicado por el usuario.
		ExecutorService pool = Executors.newFixedThreadPool(numHilos);
		List<HiloProcesador> trabajadores = new ArrayList<>();

		for (int i = 1; i <= numHilos; i++) {
			HiloProcesador trabajador = new HiloProcesador(i, gestor);
			trabajadores.add(trabajador);
			pool.execute(trabajador);
		}

		pool.shutdown();
		try {
			// Espera a que todos los hilos finalicen el procesamiento de las
			// transferencias.
			if (!pool.awaitTermination(1, TimeUnit.HOURS)) {
				pool.shutdownNow();
			}
		} catch (InterruptedException e) {
			pool.shutdownNow();
			Thread.currentThread().interrupt();
		} finally {
			try {
				gestor.cerrarFicheros();
			} catch (IOException e) {
				System.err.println("Error al cerrar los ficheros de salida: " + e.getMessage());
			}
		}

		for (HiloProcesador h : trabajadores) {
			if (h.isHuboErrorIO()) {
				return Constantes.EXIT_PROC_ERROR_IO;
			}
		}

		System.out.println("Procesado el fichero de transferencias");
		imprimirInforme(saldoInicial, gestor.getSaldoEmpresa(), trabajadores);
		return Constantes.EXIT_PROC_OK;
	}

	/**
	 * Lee todas las líneas del fichero de transferencias y valida cuenta e importe.
	 *
	 * @param fichero     ruta al fichero de transferencias
	 * @param delimitador separador de campos configurado
	 * @return lista de transferencias válidas cargadas en memoria
	 * @throws IOException              si hay error de lectura
	 * @throws IllegalArgumentException si alguna línea no cumple el formato
	 *                                  cuenta;importe
	 */
	private List<Transferencia> leerYValidarFichero(Path fichero, String delimitador) throws IOException {
		List<Transferencia> lista = new ArrayList<>();
		try (BufferedReader reader = new BufferedReader(
				new InputStreamReader(Files.newInputStream(fichero), StandardCharsets.UTF_8))) {
			String linea;
			int numLinea = 0;
			while ((linea = reader.readLine()) != null) {
				numLinea++;
				if (linea.trim().isEmpty()) {
					continue;
				}

				// Pattern.quote evita fallos si el delimitador es un carácter especial de
				// expresiones regulares.
				String[] partes = linea.split(Pattern.quote(delimitador), -1);
				if (partes.length != 2) {
					throw new IllegalArgumentException("Línea " + numLinea + " no tiene 2 campos.");
				}

				String cuenta = partes[0].trim();
				String importeTexto = partes[1].trim();

				if (!cuenta.matches("[12]\\d{8}")) {
					throw new IllegalArgumentException("Cuenta inválida en línea " + numLinea + ": " + cuenta);
				}

				double importe;
				try {
					importe = Double.parseDouble(importeTexto);
				} catch (NumberFormatException e) {
					throw new IllegalArgumentException("Importe inválido en línea " + numLinea + ": " + importeTexto);
				}

				if (importe <= 0) {
					throw new IllegalArgumentException("Importe no positivo en línea " + numLinea);
				}

				lista.add(new Transferencia(cuenta, importe));
			}
		}
		return lista;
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
	 * Imprime por salida estándar el resumen general y el desglose por cada hilo
	 * procesador.
	 *
	 * @param saldoInicial saldo con el que comenzó la cuenta de la empresa
	 * @param saldoFinal   saldo restante tras realizar los pagos
	 * @param trabajadores lista de hilos ejecutados con sus estadísticas
	 *                     individuales
	 */
	private void imprimirInforme(double saldoInicial, double saldoFinal, List<HiloProcesador> trabajadores) {
		int totalProcesadas = 0;
		int totalInternas = 0;
		int totalExternas = 0;
		int totalSinSaldo = 0;
		int totalPagadas = 0;
		double importeProcesado = 0.0;
		double importePagado = 0.0;

		for (HiloProcesador h : trabajadores) {
			totalProcesadas += h.getTotalProcesadas();
			totalInternas += h.getTotalInternas();
			totalExternas += h.getTotalExternas();
			totalSinSaldo += h.getTotalSinSaldo();
			totalPagadas += h.getTotalPagadas();
			importeProcesado = Math.round((importeProcesado + h.getImporteProcesado()) * 100.0) / 100.0;
			importePagado = Math.round((importePagado + h.getImportePagado()) * 100.0) / 100.0;
		}

		System.out.println();
		System.out.println("Resumen del procesamiento general:");
		System.out.printf(Locale.US, "Saldo inicial de la cuenta: %.2f%n", saldoInicial);
		System.out.println("Número de transferencias procesadas: " + totalProcesadas);
		System.out.println("Número de transferencias internas: " + totalInternas);
		System.out.println("Número de transferencias externas: " + totalExternas);
		System.out.println("Número de transferencias sin saldo: " + totalSinSaldo);
		System.out.println("Número de transferencias pagadas: " + totalPagadas);
		System.out.printf(Locale.US, "Importe total de las transferencias procesadas: %.2f%n", importeProcesado);
		System.out.printf(Locale.US, "Importe total de las transferencias pagadas: %.2f%n", importePagado);
		System.out.printf(Locale.US, "Saldo final de la cuenta: %.2f%n", saldoFinal);

		for (HiloProcesador h : trabajadores) {
			System.out.println();
			System.out.println(
					"Resumen del procesamiento del procesador " + h.getIdHilo() + " (hilo " + h.getIdHilo() + "):");
			System.out.println("Número de transferencias procesadas: " + h.getTotalProcesadas());
			System.out.println("Número de transferencias internas: " + h.getTotalInternas());
			System.out.println("Número de transferencias externas: " + h.getTotalExternas());
			System.out.println("Número de transferencias sin saldo: " + h.getTotalSinSaldo());
			System.out.println("Número de transferencias pagadas: " + h.getTotalPagadas());
			System.out.printf(Locale.US, "Importe de las transferencias procesadas: %.2f%n", h.getImporteProcesado());
			System.out.printf(Locale.US, "Importe total de las transferencias pagadas: %.2f%n", h.getImportePagado());
		}
	}
}
