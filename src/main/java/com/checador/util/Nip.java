package com.checador.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * NIP con que el trabajador firma en pantalla y huellas SHA-256. El NIP se guarda como
 * "pbkdf2$iteraciones$sal$hash" (PBKDF2-HMAC-SHA256 del JDK, sal aleatoria): nunca en claro.
 * Un NIP de 4 a 6 dígitos se adivina probando todos si alguien se lleva la base; lo que lo protege en uso es el
 * bloqueo por intentos (LogicaFirma). Las mismas reglas están en el front (src/motor/firma.js → validarNip).
 */
public final class Nip {

	private Nip() {}

	private static final SecureRandom AZAR = new SecureRandom();
	private static final int ITERACIONES = 120_000;

	public static String hashear(String nip) {
		byte[] sal = new byte[16];
		AZAR.nextBytes(sal);
		return "pbkdf2$" + ITERACIONES + "$" + b64(sal) + "$" + b64(pbkdf2(nip, sal, ITERACIONES));
	}

	public static boolean coincide(String nip, String guardado) {
		if (nip == null || guardado == null) return false;
		String[] p = guardado.split("\\$");
		if (p.length != 4 || !"pbkdf2".equals(p[0])) return false;
		byte[] esperado = Base64.getDecoder().decode(p[3]);
		byte[] calculado = pbkdf2(nip, Base64.getDecoder().decode(p[2]), Integer.parseInt(p[1]));
		return MessageDigest.isEqual(esperado, calculado);
	}

	/** Mismas reglas que validarNip del front: 4 a 6 dígitos, no todos iguales, no seguidos, distinto del número. */
	public static void validar(String nip, String numero) {
		Validar.que(nip != null && nip.matches("\\d{4,6}"), "El NIP debe tener de 4 a 6 números.");
		Validar.que(!nip.chars().allMatch(c -> c == nip.charAt(0)), "El NIP no puede ser el mismo número repetido.");
		boolean sube = true, baja = true;
		for (int i = 1; i < nip.length(); i++) {
			int d = nip.charAt(i) - nip.charAt(i - 1);
			sube &= d == 1;
			baja &= d == -1;
		}
		Validar.que(!sube && !baja, "El NIP no puede ser una serie seguida (1234, 4321...).");
		Validar.que(numero == null || !nip.equals(numero.trim()), "El NIP no puede ser tu número de empleado.");
	}

	public static String sha256(byte[] datos) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	public static String sha256(String texto) {
		return sha256(texto.getBytes(StandardCharsets.UTF_8));
	}

	private static byte[] pbkdf2(String nip, byte[] sal, int iteraciones) {
		try {
			PBEKeySpec spec = new PBEKeySpec(nip.toCharArray(), sal, iteraciones, 256);
			return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static String b64(byte[] b) {
		return Base64.getEncoder().encodeToString(b);
	}
}
