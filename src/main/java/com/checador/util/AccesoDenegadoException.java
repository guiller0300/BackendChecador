package com.checador.util;

/** Hay sesión, pero el rol no alcanza (o falta cambiar la contraseña temporal): 403 con el mensaje. */
public class AccesoDenegadoException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public AccesoDenegadoException(String mensaje) {
		super(mensaje);
	}
}
