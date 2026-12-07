package com.checador.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.checador.POJO.Checada;
import com.checador.POJO.Marca;
import com.checador.POJO.Reloj;

public interface ChecadasService {

	/** Checadas entre dos fechas inclusivas, en el formato del motor del front. */
	List<Checada> checadas(LocalDate desde, LocalDate hasta);

	/**
	 * Checador que se reporta por ADMS con su número de serie. Vacío si no está dado de alta (y no se permite
	 * el alta automática) o si está inactivo. Registra el último contacto.
	 */
	Optional<Reloj> relojAdms(String serie, String ipRemota);

	/** Procesa las líneas ATTLOG del push; regresa cuántas líneas se entendieron (nuevas o repetidas). */
	int registrarAttlog(Reloj reloj, String cuerpo);

	/** Inserta una checada cruda (también la usan los datos de demostración). */
	boolean registrar(Marca m);
}
