package com.checador.POJO;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cuerpo de POST /reportes/jornada-semanal. El cálculo (tope, extra doble/triple, alertas) es el de resumirPeriodo del
 * motor del front (src/motor/reportes.js → semanasJornadaExtra); el backend solo valida, ordena y da formato.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReporteSemanalRequest {
	private LocalDate desde;
	private LocalDate hasta;
	private List<Integer> personal_ids;
	private List<SemanaPersona> semanas = new ArrayList<>();
	/** Topes de ley del periodo y criterios de Reglas (texto para el pie). */
	private String notas;

	/** Una semana de nómina de una persona; todos los tiempos en minutos. */
	@Data
	@NoArgsConstructor
	@AllArgsConstructor
	public static class SemanaPersona {
		private Integer personal_id;
		private LocalDate inicio;
		private LocalDate fin;
		private Integer numero;
		private Boolean en_curso;
		private String tipo_jornada;
		private Integer tope_min;
		private Integer programado_min;
		private Integer trabajado_min;
		private Integer extra_autorizado_min;
		private Integer extra_max_diario_min;
		private Integer extra_tope_min;
		private Integer extra_pagable_min;
		private Integer dobles_min;
		private Integer triples_min;
		private Integer extra_no_autorizado_min;
		private Integer dias_con_extra;
		private String alertas;
	}
}
