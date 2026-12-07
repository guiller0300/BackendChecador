package com.checador.POJO;

import java.time.LocalTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Turno de la estación (M 06–14, V 14–22, N 22–06). El orden de la lista es el de la rotación. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Turno {
	private String clave;
	private String nombre;
	private LocalTime entrada;
	private LocalTime salida;
	private Integer comidaMin;
	private String color;
}
