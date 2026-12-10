package com.checador.seguridad;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.checador.util.SesionInvalidaException;

/**
 * Sesiones del login: un token al azar (encabezado Authorization: Bearer) ligado a la persona y su rol. Vencen tras
 * checador.sesion.horas sin uso (12 por defecto). Viven en memoria: si se reinicia el backend, se vuelve a entrar.
 */
@Component
public class SesionesUsuario {

	/** Lo que el backend sabe de quien hace la petición. */
	public record Usuario(int personalId, String numero, String nombre, Rol rol, boolean cambiar) {}

	private record Sesion(Usuario usuario, Instant vence) {}

	private static final SecureRandom AZAR = new SecureRandom();

	private final Map<String, Sesion> sesiones = new ConcurrentHashMap<>();
	private final Duration duracion;

	public SesionesUsuario(@Value("${checador.sesion.horas:12}") long horas) {
		this.duracion = Duration.ofHours(horas);
	}

	public String abrir(Usuario u) {
		Instant ahora = Instant.now();
		sesiones.values().removeIf(s -> s.vence().isBefore(ahora));
		byte[] b = new byte[32];
		AZAR.nextBytes(b);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
		sesiones.put(token, new Sesion(u, ahora.plus(duracion)));
		return token;
	}

	/** Quién es el dueño del token; cada uso extiende la sesión. */
	public Usuario usuario(String token) {
		Sesion s = token == null || token.isBlank() ? null : sesiones.get(token);
		if (s == null || s.vence().isBefore(Instant.now())) {
			if (s != null) sesiones.remove(token);
			throw new SesionInvalidaException("Tu sesión terminó. Vuelve a entrar con tu número y contraseña.");
		}
		sesiones.put(token, new Sesion(s.usuario(), Instant.now().plus(duracion)));
		return s.usuario();
	}

	/** Tras cambiar la contraseña temporal: la misma sesión ya puede todo lo de su rol. */
	public void actualizar(String token, Usuario u) {
		sesiones.computeIfPresent(token, (t, s) -> new Sesion(u, s.vence()));
	}

	public void cerrar(String token) {
		if (token != null) sesiones.remove(token);
	}

	/** Al cambiar el rol, la contraseña o quitar el acceso desde Empleados se cierran las sesiones de esa persona. */
	public void cerrarDe(int personalId) {
		sesiones.values().removeIf(s -> s.usuario().personalId() == personalId);
	}
}
