package com.checador.POJO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Renglón de reportes/constancia_vacaciones.jrxml: un año de servicio de una persona. Los textos de la persona (párrafo
 * de la constancia y resumen) vienen repetidos en cada renglón y se imprimen en el encabezado y pie de su grupo.
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class FilaVacaciones {
	private Integer personaId;
	private String numero;
	private String nombre;
	private String ingreso;
	/** Párrafo de la constancia (art. 81): antigüedad, días, prima y fecha para disfrutarlas. */
	private String texto;
	private String anio;
	private String periodo;
	private Integer dias;
	private Integer disfrutados;
	private Integer pendientes;
	private String limite;
	private String estado;
	private String fechas;
	/** 1 = pendientes con el plazo vencido (se resalta). */
	@Builder.Default private Integer resalta = 0;
	private String resumen;
}
