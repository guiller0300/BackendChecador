package com.checador.POJO;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Horario vigente de una persona entre desde y hasta (null = sin fin). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Asignacion {
	private Integer id;
	private Integer personal_id;
	private Integer horario_id;
	private LocalDate desde;
	private LocalDate hasta;
}
