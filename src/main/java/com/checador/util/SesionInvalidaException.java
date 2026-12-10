package com.checador.util;

/** La sesión del trabajador para firmar no existe o ya venció (401). */
public class SesionInvalidaException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SesionInvalidaException(String mensaje) {
		super(mensaje);
	}
}
