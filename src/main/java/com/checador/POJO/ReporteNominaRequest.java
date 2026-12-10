package com.checador.POJO;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cuerpo de POST /reportes/incidencias-nomina. Los totales de cada persona los calcula el motor del front
 * (src/motor/reportes.js → incidenciasNomina, con el mismo cálculo de Resumen semanal y Tiempo extra); el backend
 * valida, pone los datos de la persona y del patrón y da formato.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteNominaRequest {
	private LocalDate desde;
	private LocalDate hasta;
	private List<Integer> personal_ids;
	private List<PersonaNomina> personas = new ArrayList<>();
	/** Qué semanas de extra entran y si el periodo sigue abierto (notasIncidenciasNomina). */
	private String notas;

	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class PersonaNomina {
		private Integer personal_id;
		private Integer dias_programados;
		private Integer dias_trabajados;
		private Integer faltas;
		/** Retardos que no cuentan ya como falta. */
		private Integer retardos;
		private Integer faltas_por_retardos;
		private Integer trabajado_min;
		private Integer debe_min;
		private Integer dobles_min;
		private Integer triples_min;
		private Integer extra_sin_autorizar_min;
		private Integer domingos;
		private Integer descansos_trabajados;
		private Integer descanso_min;
		private Integer festivos_trabajados;
		private Integer festivo_min;
		private Integer festivos_descansados;
		private Integer dias_incapacidad;
		private Integer con_goce_min;
		private Integer sin_goce_min;
		private Integer trabajo_min;
		/** "IMSS o médico 1:30; Personal sin goce 2:00". */
		private String permisos_concepto;
		private String observaciones;
	}
}
