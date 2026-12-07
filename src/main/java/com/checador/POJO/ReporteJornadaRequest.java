package com.checador.POJO;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cuerpo de POST /reportes/registro-jornada. Las checadas las lee el backend de la base (tal como llegaron del
 * equipo); `dias` trae la lectura que hizo el motor del front (entrada, comida, salida, estado), que vive en JS.
 * Si `dias` viene vacío, el reporte sale solo con las checadas.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteJornadaRequest {
	private LocalDate desde;
	private LocalDate hasta;
	private List<Integer> personal_ids;
	private List<DiaJornada> dias = new ArrayList<>();

	/** Un día de una persona como lo calcula calcularJornada (src/motor/asistencia.js), ya con formato. */
	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class DiaJornada {
		private Integer personal_id;
		private LocalDate fecha;
		/** "05:30–13:30", "Descanso", "Festivo: Navidad"... */
		private String programado;
		private String entrada;
		/** "09:00–09:30" */
		private String comida;
		/** "05:31 (+1)" si es del día siguiente */
		private String salida;
		private Integer trabajado_min;
		/** Código del motor: OK, RETARDO, FALTA, INCOMPLETO, PERMISO, DESCANSO, FESTIVO... */
		private String estado;
		private String incidencias;
	}
}
