package principal;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

import comun.Constantes;

/**
 * Aplicación principal que solicita los parámetros al usuario, lanza de forma
 * coordinada SubApProcFT (demonio) y SubApGenFT, gestiona sus flujos y controla
 * los códigos de salida.
 */
public class ApPrinc {

	/**
	 * Punto de entrada de la aplicación principal.
	 *
	 * @param args argumentos de línea de comandos (no utilizados)
	 */
	public static void main(String[] args) {
		ApPrinc app = new ApPrinc();
		int codigoSalida = app.ejecutar();
		System.exit(codigoSalida);
	}

	/**
	 * Solicita datos por teclado, inicia ambos subprocesos y gestiona su ciclo de
	 * vida.
	 *
	 * @return código de salida de ApPrinc (0 si todo es correcto, negativo en caso
	 *         de error)
	 */
	public int ejecutar() {
		Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);

		System.out.print("Indique el nombre del fichero de transferencias (Enter para '"
				+ Constantes.NOMBRE_FICHERO_DEFECTO + "'): ");
		String nombreFichero = scanner.nextLine().trim();
		if (nombreFichero.isEmpty()) {
			nombreFichero = Constantes.NOMBRE_FICHERO_DEFECTO;
		}

		System.out
				.print("Indique la ruta donde se ubicará el fichero (Enter para '" + Constantes.RUTA_DEFECTO + "'): ");
		String ruta = scanner.nextLine().trim();
		if (ruta.isEmpty()) {
			ruta = Constantes.RUTA_DEFECTO;
		}

		int numTransferencias = leerEntero(scanner, "Indique el número de transferencias a generar: ", 0);
		int numHilos = leerEntero(scanner, "Indique el número de hilos para procesar: ", 1);

		// Construimos la ruta al ejecutable 'java' y el classpath actual del proyecto
		// en Eclipse.
		String ejecutableJava = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
		String classpath = System.getProperty("java.class.path");

		Process procesoProc = null;
		Process procesoGen = null;

		try {
			// 1. Se lanza primero SubApProcFT como proceso demonio pasándole los 4
			// argumentos.
			ProcessBuilder pbProc = new ProcessBuilder(ejecutableJava, "-Dfile.encoding=UTF-8", "-cp", classpath,
					"procesamiento.SubApProcFT", ruta, nombreFichero, String.valueOf(numTransferencias),
					String.valueOf(numHilos));
			procesoProc = pbProc.start();

			// Hilos lectores para vaciar stdout y stderr de SubApProcFT en tiempo real sin
			// bloquear buffers.
			iniciarVolcadoFlujo(procesoProc.getInputStream(), false);
			iniciarVolcadoFlujo(procesoProc.getErrorStream(), true);

			// 2. Se lanza después SubApGenFT y se le envían sus 3 parámetros por stdin en
			// UTF-8.
			ProcessBuilder pbGen = new ProcessBuilder(ejecutableJava, "-Dfile.encoding=UTF-8", "-cp", classpath,
					"generacion.SubApGenFT");
			procesoGen = pbGen.start();

			iniciarVolcadoFlujo(procesoGen.getInputStream(), false);
			iniciarVolcadoFlujo(procesoGen.getErrorStream(), true);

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

			// 3. Esperamos a que finalice la generación del fichero.
			int salidaGen = procesoGen.waitFor();
			if (salidaGen != Constantes.EXIT_GEN_OK) {
				System.err.println(
						"ApPrinc: SubApGenFT finalizó con error (código " + salidaGen + "). Deteniendo SubApProcFT...");
				if (procesoProc.isAlive()) {
					procesoProc.destroyForcibly();
				}
				return Constantes.EXIT_APPRINC_ERROR_GEN;
			}

			// 4. Si la generación tuvo éxito, esperamos a que SubApProcFT complete el
			// procesamiento.
			int salidaProc = procesoProc.waitFor();
			if (salidaProc != Constantes.EXIT_PROC_OK) {
				System.err.println("ApPrinc: SubApProcFT finalizó con error (código " + salidaProc + ").");
				return Constantes.EXIT_APPRINC_ERROR_PROC;
			}

			System.out.println("ApPrinc: Ejecución completa finalizada con éxito.");
			return Constantes.EXIT_APPRINC_OK;

		} catch (IOException e) {
			System.err.println("ApPrinc: Error de entrada/salida al gestionar subprocesos: " + e.getMessage());
			detenerSiVive(procesoGen);
			detenerSiVive(procesoProc);
			return Constantes.EXIT_APPRINC_ERROR_IO;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			detenerSiVive(procesoGen);
			detenerSiVive(procesoProc);
			return Constantes.EXIT_APPRINC_ERROR_IO;
		}
	}

	/**
	 * Solicita un número entero por consola hasta que el usuario introduzca un
	 * valor >= minimo.
	 *
	 * @param scanner lector de entrada estándar
	 * @param mensaje texto mostrado al usuario
	 * @param minimo  valor mínimo permitido
	 * @return entero válido introducido por el usuario
	 */
	private int leerEntero(Scanner scanner, String mensaje, int minimo) {
		while (true) {
			System.out.print(mensaje);
			String linea = scanner.nextLine().trim();
			try {
				int valor = Integer.parseInt(linea);
				if (valor >= minimo) {
					return valor;
				}
				System.out.println("Por favor, introduzca un número entero mayor o igual que " + minimo + ".");
			} catch (NumberFormatException e) {
				System.out.println("Entrada no válida. Introduzca un número entero.");
			}
		}
	}

	/**
	 * Crea un hilo demonio que lee línea a línea un flujo de un subproceso y lo
	 * muestra por consola.
	 *
	 * @param stream  flujo de salida o error del proceso hijo
	 * @param esError true para redirigir a System.err, false para System.out
	 */
	private void iniciarVolcadoFlujo(InputStream stream, boolean esError) {
		Thread lector = new Thread(() -> {
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
				String linea;
				while ((linea = reader.readLine()) != null) {
					if (esError) {
						System.err.println(linea);
					} else {
						System.out.println(linea);
					}
				}
			} catch (IOException ignored) {
				// El flujo se cierra cuando finaliza o se destruye el subproceso.
			}
		});
		lector.setDaemon(true);
		lector.start();
	}

	/**
	 * Fuerza la detención de un proceso hijo si todavía sigue en ejecución.
	 *
	 * @param proceso referencia al subproceso a detener
	 */
	private void detenerSiVive(Process proceso) {
		if (proceso != null && proceso.isAlive()) {
			proceso.destroyForcibly();
		}
	}
}