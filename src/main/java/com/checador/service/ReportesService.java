package com.checador.service;

import java.time.LocalDate;
import java.util.List;

import com.checador.POJO.ReporteDescansosRequest;
import com.checador.POJO.ReporteFaltasRequest;
import com.checador.POJO.ReporteNominaRequest;
import com.checador.POJO.SaldoVacaciones;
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

	/**
	 * Descansos, domingos y festivos (arts. 69, 71, 73-75 y 784 fr. IX y XI LFT): por persona, los domingos, descansos y
	 * festivos trabajados, los festivos descansados y los días seguidos sin descanso, con las checadas de cada día.
	 */
	Archivo descansosFestivos(ReporteDescansosRequest r, Formato formato);

	/**
	 * Faltas, permisos e incapacidades (art. 784 fr. III, 42 fr. II y 47 fr. X LFT): por persona, cada falta y cada
	 * permiso con su concepto y tiempo con o sin goce, y el aviso cuando lleva más de 3 faltas en 30 días.
	 */
	Archivo faltasPermisos(ReporteFaltasRequest r, Formato formato);

	/**
	 * Incidencias para nómina (respaldo del art. 804 fr. II y IV LFT): un renglón por persona con los totales del
	 * periodo de pago, horas en decimal. Solo Excel.
	 */
	Archivo incidenciasNomina(ReporteNominaRequest r, Formato formato);

	/** Saldo de vacaciones por antigüedad (arts. 76 y 81 LFT) a una fecha; null = hoy. */
	List<SaldoVacaciones> saldosVacaciones(List<Integer> personalIds, LocalDate fecha);

	/** Constancia anual de antigüedad y vacaciones (art. 81 LFT), una hoja por persona para firma (PDF). */
	Archivo constanciaVacaciones(List<Integer> personalIds, LocalDate fecha);

	/** Acuerdo para el registro electrónico de la jornada (hace prueba plena si se acordó, art. 132 fr. XXXIV): una hoja por persona. */
	Archivo acuerdoRegistro(List<Integer> personalIds, LocalDate fecha);
}
