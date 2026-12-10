package com.checador.POJO;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cuerpo de POST /reportes/faltas-permisos. Qué es falta, qué permiso hubo y cuánto es con o sin goce lo decide el
 * motor del front (src/motor/reportes.js → diasFaltasPermisos); el backend valida, ordena y da formato.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteFaltasRequest {
	private LocalDate desde;
	private LocalDate hasta;
	private List<Integer> personal_ids;
	private List<Incidencia> dias = new ArrayList<>();

	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class Incidencia {
		private Integer personal_id;
		private LocalDate fecha;
		private String programado;
		/** FALTA o PERMISO. */
		private String tipo;
		/** Forma del permiso: "Día completo", "Sale y regresa 10:00–11:30"... */
		private String forma;
		private String conceptos;
		private Integer con_goce_min;
		private Integer sin_goce_min;
		private Integer trabajo_min;
		/** El concepto es incapacidad del IMSS (art. 42 fr. II). */
		private Boolean incapacidad;
		/** Faltas en los 30 días que terminan ese día, si son 4 o más (art. 47 fr. X). */
		private Integer faltas_30_dias;
		private String detalle;
	}
}
