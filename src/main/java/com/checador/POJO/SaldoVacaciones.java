package com.checador.POJO;

import java.time.LocalDate;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Respuesta de GET /reportes/vacaciones: saldo de vacaciones de una persona a una fecha (ver service.Vacaciones). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaldoVacaciones {
	private Integer personal_id;
	private String numero;
	private String nombre;
	private LocalDate ingreso;
	/** "2 años y 9 meses". */
	private String antiguedad;
	private Integer anios_cumplidos;
	/** Años de servicio que se llevan (los últimos 18 meses o desde vacacionesDesde), del más antiguo al más reciente. */
	private List<AnioVacaciones> anios;
	private Integer pendientes;
	/** Pendientes con el plazo de 6 meses del art. 81 vencido. */
	private Integer vencidos;
	/** Tomadas a cuenta del año en curso. */
	private Integer anticipadas;
	private List<LocalDate> programadas;
	private LocalDate proximo_aniversario;
	private Integer dias_proximo;
	/** Por qué no se pudo calcular (p. ej. sin fecha de ingreso). */
	private String aviso;

	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class AnioVacaciones {
		private Integer numero;
		private LocalDate inicio;
		private LocalDate aniversario;
		private Integer dias;
		private Integer disfrutados;
		private Integer pendientes;
		private LocalDate limite;
		private Boolean vencido;
		private List<LocalDate> fechas;
	}
}
