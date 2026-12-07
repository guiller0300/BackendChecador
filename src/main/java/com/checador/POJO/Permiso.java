package com.checador.POJO;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Permiso de un día: ENTRADA_TARDE, SALIDA_ANTICIPADA, SALIDA_REGRESO o DIA_COMPLETO. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Permiso {
	private Integer id;
	private Integer personal_id;
	private LocalDate fecha;
	private String tipo;
	private LocalTime hora;
	private LocalTime hasta;
	private Integer minutos;
	private List<PermisoParte> partes = new ArrayList<>();
	private String motivo;
}
