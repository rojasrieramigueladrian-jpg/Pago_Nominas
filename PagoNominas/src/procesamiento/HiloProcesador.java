package procesamiento;

import java.io.IOException;

import comun.Constantes;
import comun.Transferencia;

/**
 * Tarea concurrente que procesa transferencias obtenidas del GestorCuenta.
 * Implementa Runnable para ejecutarse dentro de un ExecutorService y mantiene
 * las estadísticas individuales de cada hilo.
 */

public class HiloProcesador implements Runnable {

	private final int idHilo;
	private final GestorCuenta gestor;

	private int totalProcesadas;
	private int totalInternas;
	private int totalExternas;
	private int totalSinSaldo;
	private int totalPagadas;
	private double importeProcesado;
	private double importePagado;
	private boolean huboErrorIO;

	/**
	 * Crea un procesador asociado a un identificador de hilo y al gestor
	 * compartido.
	 *
	 * @param idHilo número identificador del hilo procesador
	 * @param gestor recurso compartido con las transferencias y el saldo
	 */
	public HiloProcesador(int idHilo, GestorCuenta gestor) {
		this.idHilo = idHilo;
		this.gestor = gestor;
	}

	/**
	 * Ejecuta el bucle de extracción y procesamiento de transferencias hasta agotar
	 * la lista.
	 */
	@Override
	public void run() {

		Transferencia transferencia;

		while ((transferencia = gestor.obtenerSiguienteTransferencia()) != null) {

			// Si la transferencia es interna, se simula la validación de 1 segundo fuera
			// del bloqueo.

			if (transferencia.esInterna()) {
				try {
					Thread.sleep(Constantes.RETARDO_TRANSFERENCIA_INTERNA);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					break;
				}
			}

			try {
				boolean pagada = gestor.procesarPagoYEscribir(transferencia);
				double importe = transferencia.getImporte();

				totalProcesadas++;
				importeProcesado = Math.round((importeProcesado + importe) * 100.0) / 100.0;

				if (transferencia.esInterna()) {
					totalInternas++;
				} else {
					totalExternas++;
				}

				if (pagada) {
					totalPagadas++;
					importePagado = Math.round((importePagado + importe) * 100.0) / 100.0;
				} else {
					totalSinSaldo++;
				}
			} catch (IOException e) {
				huboErrorIO = true;
				System.err.println("Error de E/S en hilo " + idHilo + ": " + e.getMessage());
				break;
			}
		}
	}

	public int getIdHilo() {
		return idHilo;
	}

	public int getTotalProcesadas() {
		return totalProcesadas;
	}

	public int getTotalInternas() {
		return totalInternas;
	}

	public int getTotalExternas() {
		return totalExternas;
	}

	public int getTotalSinSaldo() {
		return totalSinSaldo;
	}

	public int getTotalPagadas() {
		return totalPagadas;
	}

	public double getImporteProcesado() {
		return importeProcesado;
	}

	public double getImportePagado() {
		return importePagado;
	}

	public boolean isHuboErrorIO() {
		return huboErrorIO;
	}

}
