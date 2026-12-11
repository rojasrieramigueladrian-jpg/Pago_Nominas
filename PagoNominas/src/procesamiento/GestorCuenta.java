package procesamiento;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import comun.Transferencia;

/**
 * Recurso compartido entre los hilos procesadores. Recibe la lista de
 * transferencias, el saldo inicial, las rutas de los ficheros de salida y el
 * delimitador; gestiona de forma sincronizada el reparto de transferencias, el
 * saldo de la empresa y la escritura en disco.
 */

public class GestorCuenta {

	private final List<Transferencia> transferencias;
	private int indiceActual;
	private double saldoEmpresa;
	private final String delimitador;

	private final BufferedWriter writerInternas;
	private final BufferedWriter writerExternas;
	private final BufferedWriter writerSinSaldo;

	/**
	 * Inicializa el gestor con las transferencias en memoria y abre los tres
	 * ficheros de salida.
	 *
	 * @param transferencias lista completa de transferencias leídas del fichero
	 * @param saldoInicial   saldo inicial aleatorio calculado para la cuenta de la
	 *                       empresa
	 * @param rutaInternas   ruta del fichero de transferencias internas
	 * @param rutaExternas   ruta del fichero de transferencias externas
	 * @param rutaSinSaldo   ruta del fichero de transferencias sin saldo
	 * @param delimitador    carácter separador de campos
	 * @throws IOException si ocurre algún error al abrir los ficheros de salida
	 */
	public GestorCuenta(List<Transferencia> transferencias, double saldoInicial, Path rutaInternas, Path rutaExternas,
			Path rutaSinSaldo, String delimitador) throws IOException {
		this.transferencias = transferencias;
		this.indiceActual = 0;
		this.saldoEmpresa = saldoInicial;
		this.delimitador = delimitador;

		this.writerInternas = new BufferedWriter(
				new OutputStreamWriter(Files.newOutputStream(rutaInternas), StandardCharsets.UTF_8));
		this.writerExternas = new BufferedWriter(
				new OutputStreamWriter(Files.newOutputStream(rutaExternas), StandardCharsets.UTF_8));
		this.writerSinSaldo = new BufferedWriter(
				new OutputStreamWriter(Files.newOutputStream(rutaSinSaldo), StandardCharsets.UTF_8));
	}

	public synchronized double getSaldoEmpresa() {
		return saldoEmpresa;
	}

	/**
	 * Entrega la siguiente transferencia pendiente de procesar de forma exclusiva a
	 * un hilo.
	 *
	 * @return siguiente Transferencia disponible, o null si ya se han repartido
	 *         todas
	 */
	public synchronized Transferencia obtenerSiguienteTransferencia() {
		if (indiceActual < transferencias.size()) {
			Transferencia t = transferencias.get(indiceActual);
			indiceActual++;
			return t;
		}
		return null;
	}

	/**
	 * Comprueba si hay saldo suficiente para pagar la transferencia, actualiza el
	 * saldo y la escribe en el fichero correspondiente.
	 *
	 * @param transferencia transferencia que se intenta abonar
	 * @return true si hubo saldo y se pagó; false si se registró como transferencia
	 *         sin saldo
	 * @throws IOException si falla la escritura en alguno de los ficheros de salida
	 */
	public synchronized boolean procesarPagoYEscribir(Transferencia transferencia) throws IOException {
		double importe = transferencia.getImporte();
		String linea = transferencia.aLineaSalida(delimitador);

		// Comprobación y descuento atómicos para evitar que dos hilos dejen el saldo en
		// negativo.
		if (saldoEmpresa >= importe) {
			saldoEmpresa = Math.round((saldoEmpresa - importe) * 100.0) / 100.0;
			if (transferencia.esInterna()) {
				writerInternas.write(linea);
				writerInternas.newLine();
			} else {
				writerExternas.write(linea);
				writerExternas.newLine();
			}
			return true;
		} else {
			writerSinSaldo.write(linea);
			writerSinSaldo.newLine();
			return false;
		}
	}

	/**
	 * Vacía los búferes y cierra de forma segura los tres ficheros de salida.
	 *
	 * @throws IOException si ocurre un error al cerrar alguno de los flujos
	 */
	public void cerrarFicheros() throws IOException {
		IOException error = null;
		for (BufferedWriter writer : new BufferedWriter[] { writerInternas, writerExternas, writerSinSaldo }) {
			if (writer != null) {
				try {
					writer.flush();
					writer.close();
				} catch (IOException e) {
					if (error == null) {
						error = e;
					}
				}
			}
		}
		if (error != null) {
			throw error;
		}
	}
}
