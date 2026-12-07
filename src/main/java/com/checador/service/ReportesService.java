package com.checador.service;

import java.time.LocalDate;
import java.util.List;

import com.checador.POJO.ReporteJornadaRequest;
import com.checador.POJO.ReporteSemanalRequest;
import com.checador.service.GeneradorReportes.Formato;

/** Reportes que pide la ley (ver docs/DISENO.md §8 del front). */
public interface ReportesService {

	/** Archivo generado: bytes, tipo MIME y nombre sugerido. */
	record Archivo(byte[] contenido, String tipo, String nombre) {}

	/**
	 * Registro electrónico de la jornada (art. 132 fr. XXXIV, art. 804 fr. III LFT): por persona y día, las checadas tal
	 * como llegaron del equipo y la lectura del motor (entrada, comida, salida, estado), con firma de conformidad.
	 */
	Archivo registroJornada(ReporteJornadaRequest r, Formato formato);

	/**
	 * Jornada semanal y tiempo extra (arts. 59, 61, 66-68 y 784 fr. VIII LFT): por persona y semana, horas contra el tope,
	 * extra pagable al doble y al triple, y lo que pasa los máximos de ley.
	 */
	Archivo jornadaSemanal(ReporteSemanalRequest r, Formato formato);

	/** Acuerdo para el registro electrónico de la jornada (hace prueba plena si se acordó, art. 132 fr. XXXIV): una hoja por persona. */
	Archivo acuerdoRegistro(List<Integer> personalIds, LocalDate fecha);
}
