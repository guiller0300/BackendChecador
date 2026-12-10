package com.checador.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.checador.util.SesionInvalidaException;

/**
 * Sesiones cortas del trabajador en la pantalla para firmar: un token al azar ligado a la persona, que vence a los
 * 5 minutos sin uso. Viven en memoria: si se reinicia el backend, la persona vuelve a poner su número y NIP.
 */
@Component
public class SesionesTrabajador {

	public static final Duration DURACION = Duration.ofMinutes(5);
	private static final SecureRandom AZAR = new SecureRandom();

	private record Sesion(int personalId, Instant vence) {}

	private final Map<String, Sesion> sesiones = new ConcurrentHashMap<>();

	public String abrir(int personalId) {
		Instant ahora = Instant.now();
		sesiones.values().removeIf(s -> s.vence().isBefore(ahora));
		byte[] b = new byte[32];
		AZAR.nextBytes(b);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
		sesiones.put(token, new Sesion(personalId, ahora.plus(DURACION)));
		return token;
	}

	/** La persona de la sesión; cada uso la extiende otros 5 minutos. */
	public int personal(String token) {
		Sesion s = token == null ? null : sesiones.get(token);
		if (s == null || s.vence().isBefore(Instant.now())) {
			if (token != null) sesiones.remove(token);
			throw new SesionInvalidaException("Tu sesión terminó. Vuelve a poner tu número y tu NIP.");
		}
		sesiones.put(token, new Sesion(s.personalId(), Instant.now().plus(DURACION)));
		return s.personalId();
	}

	public void cerrar(String token) {
		if (token != null) sesiones.remove(token);
	}

	/** Al cambiar o quitar el NIP desde RH se cierran las sesiones abiertas de esa persona. */
	public void cerrarDe(int personalId) {
		sesiones.values().removeIf(s -> s.personalId() == personalId);
	}
}
