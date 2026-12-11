package comun;

/**
 * Representa una transferencia de nómina leída desde el fichero de
 * transferencias. Recibe la cuenta de destino y el importe; permite consultar
 * sus datos y si es interna.
 */

public class Transferencia {

	private final String cuentaDestino;
	private final double importe;
	private final boolean interna;

	/**
	 * Construyo la transferencia validando los datos básicos y determinando su
	 * tipo.
	 *
	 * @param cuentaDestino cuenta bancaria de 9 dígitos del empleado
	 * @param importe       importe de la nómina a transferir
	 */
	public Transferencia(String cuentaDestino, double importe) {
		this.cuentaDestino = cuentaDestino;
		this.importe = importe;

		this.interna = cuentaDestino != null
				&& cuentaDestino.startsWith(String.valueOf(Constantes.DIGITO_CUENTA_INTERNA));

	}

	public String getCuentaDestino() {
		return cuentaDestino;
	}

	public double getImporte() {
		return importe;
	}

	/**
	 * Indica si la transferencia es interna (cuenta iniciada en 1).
	 *
	 * @return true si es transferencia interna, false en caso contrario
	 */
	public boolean esInterna() {
		return interna;
	}

	/**
	 * Formatea la transferencia para escribirla en los ficheros de salida.
	 *
	 * @param delimitador separador de campos configurado
	 * @return línea formateada con cuenta, delimitador e importe con dos decimales
	 */
	public String aLineaSalida(String delimitador) {
		// Se usa Locale.US para asegurar el punto decimal de forma consistente
		// independientemente del idioma del SO.
		return String.format(java.util.Locale.US, "%s%s%.2f", cuentaDestino, delimitador, importe);
	}

}
