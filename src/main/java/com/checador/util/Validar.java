package com.checador.util;

import java.util.Set;

/** Validaciones simples; los mensajes llegan tal cual al aviso del front. */
public final class Validar {

	private Validar() {}

	public static void que(boolean condicion, String mensaje) {
		if (!condicion) throw new IllegalArgumentException(mensaje);
	}

	public static void texto(String valor, int max, String campo) {
		que(valor != null && !valor.isBlank(), "Falta " + campo + ".");
		que(valor.length() <= max, campo + " no puede pasar de " + max + " caracteres.");
	}

	public static void opcion(String valor, Set<String> opciones, String campo) {
		que(valor != null && opciones.contains(valor), campo + " debe ser uno de " + opciones + ".");
	}

	/** "" o espacios → null. */
	public static String limpio(String valor) {
		return valor == null || valor.isBlank() ? null : valor.trim();
	}
}
