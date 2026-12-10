package com.checador.service;

import java.time.LocalDate;
import java.util.List;

import com.checador.POJO.EstadoNip;
import com.checador.POJO.FirmaExtra;

/**
 * El trabajador acepta (o no) su tiempo extra firmando en pantalla: entra con su número y su NIP, ve el texto, firma y
 * el backend guarda lo que firmó con su SHA-256, encadenado a la firma anterior.
 */
public interface FirmaService {

	// ----- NIP (RH) -----
	List<EstadoNip> estadosNip();
	/** RH asigna o reinicia el NIP: la persona tendrá que cambiarlo antes de firmar. */
	EstadoNip asignarNip(int personalId, String nip);
	void quitarNip(int personalId);

	// ----- Pantalla del trabajador -----
	Sesion entrar(String numero, String nip);
	Sesion cambiarNip(String token, String nipNuevo);
	void salir(String token);
	List<Pendiente> pendientes(String token);
	FirmaExtra firmar(String token, int autorizacionId, FirmaRequest datos, String equipo);

	// ----- Consulta y verificación -----
	List<FirmaExtra> firmasDe(int autorizacionId);
	FirmaExtra firma(long id);
	byte[] imagen(long id);
	Verificacion verificar();

	record Sesion(String token, int personal_id, String nombre, boolean cambiar_nip, long vence_en_seg) {}

	/** Autorización pendiente de la persona, con los dos textos que puede firmar. */
	record Pendiente(int id, LocalDate fecha, int minutos, String motivo, String autorizo, boolean ya_trabajado, boolean puede_rechazar,
			String texto_acepto, String texto_rechazo) {}

	/** minutos: los que la persona vio al firmar; si la autorización cambió mientras tanto, no se firma. */
	record FirmaRequest(String decision, Integer minutos, String firma_png, String trazos) {}

	record Verificacion(int total, int correctas, List<String> errores) {}
}
