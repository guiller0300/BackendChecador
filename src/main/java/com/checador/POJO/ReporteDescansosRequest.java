package com.checador.POJO;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cuerpo de POST /reportes/descansos-festivos. Qué día es domingo, descanso o festivo trabajado y los días seguidos sin
 * descanso los decide el motor del front (src/motor/reportes.js → diasDescansosFestivos); el backend pone las checadas.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteDescansosRequest {
	private LocalDate desde;
	private LocalDate hasta;
	private List<Integer> personal_ids;
	private List<DiaDescanso> dias = new ArrayList<>();

	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class DiaDescanso {
		private Integer personal_id;
		private LocalDate fecha;
		private String programado;
		private String entrada;
		private String salida;
		private Integer trabajado_min;
		/** Trabajó en domingo: prima dominical (art. 71). */
		private Boolean domingo;
		/** Trabajó en su día de descanso (art. 73). */
		private Boolean descanso_trabajado;
		/** Nombre del festivo si ese día lo es (art. 74). */
		private String festivo;
		/** Trabajó el festivo (art. 75). */
		private Boolean festivo_trabajado;
		/** Días seguidos trabajados si llega a 7 o más (art. 69). */
		private Integer dias_seguidos;
		private String conceptos;
		private String incidencias;
	}
}
