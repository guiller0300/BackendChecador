package com.checador.POJO;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Cuerpo de POST /asignaciones. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NuevaAsignacion {
	private Integer personal_id;
	private Integer horario_id;
	private LocalDate desde;
}
