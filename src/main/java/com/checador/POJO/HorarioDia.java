package com.checador.POJO;

import java.time.LocalTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Programación de un día de la semana. Salida menor que la entrada = cruza medianoche. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HorarioDia {
	private LocalTime entrada;
	private LocalTime salida;
	private Integer comidaMin;
}
