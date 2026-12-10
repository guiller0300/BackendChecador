package com.checador.DAO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import com.checador.POJO.EstadoNip;
import com.checador.POJO.FirmaExtra;

public interface FirmasDAO {
	// ----- NIP -----
	List<EstadoNip> estadosNip();
	Optional<EstadoNip> estadoNip(int personalId);
	Optional<String> nipHash(int personalId);
	/** Alta o cambio del NIP: reinicia intentos y bloqueo. */
	void guardarNip(int personalId, String nipHash, boolean cambiar);
	void quitarNip(int personalId);
	void registrarIntento(int personalId, int intentos, LocalDateTime bloqueadoHasta);

	// ----- Firmas (solo se insertan) -----
	long insertar(FirmaExtra f, byte[] png, String trazos);
	/** Hash de la última firma (la cadena); vacío si no hay ninguna. */
	Optional<String> ultimoHash();
	Optional<FirmaExtra> buscar(long id);
	List<FirmaExtra> porAutorizacion(int autorizacionId);
	Optional<byte[]> imagen(long id);
	/** Todas, en orden de id, con su imagen y trazos: para verificar la cadena. */
	void recorrer(Consumer<Completa> porFila);

	/** Autorizaciones que dicen estar firmadas en pantalla pero cuya firma ya no existe. */
	List<Integer> autorizacionesSinFirma();

	record Completa(FirmaExtra firma, byte[] png, String trazos) {}
}
