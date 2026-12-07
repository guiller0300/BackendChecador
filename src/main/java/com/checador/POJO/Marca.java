package com.checador.POJO;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Checada cruda tal como llega del equipo (tabla checador_marcas). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Marca {
	private Long id;
	private Integer reloj_id;
	private String numero_empleado;
	private Integer personal_id;
	private LocalDateTime fecha_hora;
	private Integer estado;
	private String verificacion;
}
