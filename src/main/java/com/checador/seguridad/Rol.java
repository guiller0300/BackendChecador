package com.checador.seguridad;

/**
 * Roles del login, de menos a más. Cada uno puede lo de los anteriores.
 * Las mismas reglas están en el front (src/motor/sesion.js → puede).
 */
public enum Rol {
	/** Ver pantallas y sacar reportes; no guarda nada. */
	CONSULTA,
	/** Operación: permisos, cambios de turno y autorizar tiempo extra. */
	ENCARGADO,
	/** Todo: configuración (empleados, horarios, reglas...), NIP y usuarios. */
	ADMINISTRADOR;

	public boolean puede(Rol requerido) {
		return compareTo(requerido) >= 0;
	}

	/** null si el texto no es un rol. */
	public static Rol de(String texto) {
		if (texto == null) return null;
		try {
			return valueOf(texto.trim().toUpperCase());
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
